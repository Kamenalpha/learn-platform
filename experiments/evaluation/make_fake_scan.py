"""把纯文本排版成"模拟扫描件"(纯图片 PDF, 无文字层), 用于验证 OCR 解析链路。

用法: python make_fake_scan.py <输入.txt> <输出.pdf> [篇数]
- A4, 200 dpi, 宋体类衬线字体 (Noto Serif CJK SC)
- 每页随机轻微倾斜(±0.8°)、纸张底色与噪点、轻微模糊、JPEG 压缩, 模拟扫描/拍照效果
- 固定随机种子, 结果可复现; 打印每篇起始页码, 并输出 <输出.pdf>.pages.json(每页对应原文, 换行已去掉), 供题集标注与校验证据页
"""
import io, json, random, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import img2pdf

FONT = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Regular.ttc"
W, H, MARGIN, SIZE, LEADING = 1654, 2339, 170, 34, 1.75


def sc_font(size):
    for idx in range(10):
        f = ImageFont.truetype(FONT, size, index=idx)
        if f.getname()[0].endswith("SC"):
            return f
    raise SystemExit("未找到 Noto Serif CJK SC")


def wrap(text, font, width):
    lines = []
    for para in text.split("\n"):
        cur = ""
        for ch in para:
            if font.getlength(cur + ch) > width:
                lines.append(cur)
                cur = ch
            else:
                cur += ch
        lines.append(cur)
    return lines


def render_pages(lines, font, title_font, titles):
    pages, starts, y, page = [], {}, None, None
    page_text = [[]]
    step = int(SIZE * LEADING)

    def new_page():
        img = Image.new("L", (W, H), 255)
        return img, ImageDraw.Draw(img), MARGIN

    for line in lines:
        if page is None or y + step > H - MARGIN:
            if page is not None:
                pages.append(page[0])
                page_text.append([])
            page = new_page()
            y = page[2]
        is_title = line in titles
        if is_title:
            starts.setdefault(line, len(pages) + 1)
        page_text[-1].append(line)
        page[1].text((MARGIN, y), line, fill=20, font=title_font if is_title else font)
        y += int(step * (1.4 if is_title else 1))
    pages.append(page[0])
    return pages, starts, ["".join(t) for t in page_text]


def degrade(img, rnd):
    img = img.rotate(rnd.uniform(-0.8, 0.8), resample=Image.BICUBIC, fillcolor=255)
    paper = Image.effect_noise((W, H), 18).point(lambda v: 225 + v // 12)
    img = Image.composite(img, paper, img.point(lambda v: 255 if v < 200 else 0))
    img = img.filter(ImageFilter.GaussianBlur(0.6))
    buf = io.BytesIO()
    img.save(buf, "JPEG", quality=70, dpi=(200, 200))
    return buf.getvalue()


def main():
    src, dst = sys.argv[1], sys.argv[2]
    n = int(sys.argv[3]) if len(sys.argv) > 3 else 2
    text = open(src, encoding="utf-8").read().rstrip("\n")
    parts = text.split("\n\n\n")[:n]
    titles = {p.split("\n", 1)[0] for p in parts}
    font, title_font = sc_font(SIZE), sc_font(int(SIZE * 1.3))
    lines = wrap("\n\n".join(parts), font, W - 2 * MARGIN)
    pages, starts, page_text = render_pages(lines, font, title_font, titles)
    rnd = random.Random(20261013)
    with open(dst, "wb") as f:
        f.write(img2pdf.convert([degrade(p, rnd) for p in pages]))
    with open(dst + ".pages.json", "w", encoding="utf-8") as f:
        json.dump({"source": src, "pages": page_text}, f, ensure_ascii=False, indent=1)
    print(f"pages={len(pages)}")
    for t, p in sorted(starts.items(), key=lambda kv: kv[1]):
        print(f"start_page={p}\t{t}")


if __name__ == "__main__":
    main()
