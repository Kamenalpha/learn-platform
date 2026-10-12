"""Run: .venv/Scripts/python.exe services/embedding/embed_server_check.py (uses the existing local ONNX model)."""
import asyncio
import math

from embed_server import EmbeddingRequest, embeddings, health, MAX_BATCH

for value in ([], "", " ", ["text"] * (MAX_BATCH + 1), "x" * 16001):
    try:
        EmbeddingRequest(input=value)
    except ValueError:
        pass
    else:
        raise AssertionError("invalid input accepted")
print("embedding input bounds: passed", flush=True)
data = embeddings(EmbeddingRequest(input=["什么是操作系统？", "进程与线程"]))
assert [item["index"] for item in data["data"]] == [0, 1]
for item in data["data"]:
    vector = item["embedding"]
    assert len(vector) == 512 and all(math.isfinite(value) for value in vector)
    assert abs(sum(value * value for value in vector) - 1) < 1e-5
assert data["usage"]["prompt_tokens"] > 0
assert asyncio.run(health())["model_loaded"] is True
print("embedding input bounds, dimensions, normalization and health: passed")
