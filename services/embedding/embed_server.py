# 本地嵌入服务:OpenAI 兼容 /v1/embeddings 端点(onnxruntime 实现,无需 torch)
# 模型与项目配置一致:BAAI/bge-small-zh-v1.5(512 维,CLS 池化,输出已 L2 归一化)
# 启动:.venv/Scripts/python.exe services/embedding/embed_server.py(端口 9100)
# 用途:未配置 SiliconFlow Key 时的本地替代,EMBED_BASE_URL=http://localhost:9100
import os
import time
from functools import lru_cache
from pathlib import Path
from threading import Lock

import numpy as np
import onnxruntime as ort
from fastapi import FastAPI
from pydantic import BaseModel, field_validator
from tokenizers import Tokenizer
import uvicorn

MODEL_DIR = os.environ.get("EMBED_MODEL_DIR", str(Path(__file__).resolve().parents[2] / "deploy/local/.runtime/data/models/bge-small-zh-v1.5"))
PORT = int(os.environ.get("EMBED_SERVER_PORT", "9100"))
MAX_LEN = 512
MAX_BATCH = int(os.environ.get("EMBED_MAX_BATCH", "16"))

app = FastAPI(title="local-embeddings")
_session: ort.InferenceSession | None = None
_inference_lock = Lock()


def get_session() -> ort.InferenceSession:
    global _session
    if _session is None:
        options = ort.SessionOptions()
        options.intra_op_num_threads = 1
        options.inter_op_num_threads = 1
        _session = ort.InferenceSession(
            os.path.join(MODEL_DIR, "onnx", "model.onnx"),
            sess_options=options,
            providers=["CPUExecutionProvider"],
        )
    return _session


@lru_cache(maxsize=1)
def get_tokenizer() -> Tokenizer:
    tok = Tokenizer.from_file(os.path.join(MODEL_DIR, "tokenizer.json"))
    tok.enable_truncation(max_length=MAX_LEN)
    tok.enable_padding()  # 动态 pad 到批内最长,attention_mask 随之生成
    return tok


@app.get("/health")
async def health():
    ok = _session is not None
    return {"status": "ok", "model_loaded": ok}


def embed(texts: list[str]) -> np.ndarray:
    tok = get_tokenizer()
    enc = tok.encode_batch(texts)
    ids = np.array([e.ids for e in enc], dtype=np.int64)
    mask = np.array([e.attention_mask for e in enc], dtype=np.int64)
    feeds = {"input_ids": ids, "attention_mask": mask}
    names = {i.name for i in get_session().get_inputs()}
    if "token_type_ids" in names:
        feeds["token_type_ids"] = np.zeros_like(ids)
    out = get_session().run(None, feeds)[0]
    # 3 维 = last_hidden_state(batch,seq,hidden)→ CLS 池化;2 维 = 已池化的(batch,hidden)
    if out.ndim == 3:
        cls = out[:, 0, :]
    elif out.ndim == 2:
        cls = out
    else:
        raise ValueError(f"unexpected onnx output shape: {out.shape}")
    norm = np.linalg.norm(cls, axis=1, keepdims=True)
    norm[norm == 0] = 1.0
    return cls / norm


class EmbeddingRequest(BaseModel):
    input: str | list[str]
    model: str | None = None

    @field_validator("input")
    @classmethod
    def bounded_input(cls, value):
        texts = [value] if isinstance(value, str) else value
        if not 1 <= len(texts) <= MAX_BATCH or any(not text.strip() or len(text) > 16000 for text in texts):
            raise ValueError(f"input requires 1–{MAX_BATCH} non-empty texts, each at most 16000 characters")
        return value


@app.post("/v1/embeddings")
def embeddings(req: EmbeddingRequest):
    texts = [req.input] if isinstance(req.input, str) else list(req.input)
    t0 = time.time()
    # ponytail: 单进程串行推理限制峰值内存；吞吐提升时再增加实例并按内存分配批次。
    with _inference_lock:
        vectors = embed(texts)
        token_count = sum(len(get_tokenizer().encode(text).ids) for text in texts)
    ms = int((time.time() - t0) * 1000)
    return {
        "object": "list",
        "model": req.model or "bge-small-zh-v1.5",
        "data": [
            {
                "object": "embedding",
                "index": i,
                "embedding": [round(float(x), 7) for x in vectors[i]],
            }
            for i in range(len(texts))
        ],
        "usage": {
            "prompt_tokens": token_count,
            "total_tokens": token_count,
        },
        "elapsed_ms": ms,
    }


if __name__ == "__main__":
    embed(["启动检查"])
    uvicorn.run(app, host=os.environ.get("EMBED_SERVER_HOST", "127.0.0.1"), port=PORT, log_level="warning")
