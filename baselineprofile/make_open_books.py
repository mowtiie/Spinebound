# Writes the test books of the open-book benchmarks: python make_open_books.py <existing folder>
import zipfile, sys, os, random, struct, zlib
out = sys.argv[1]
rng = random.Random(7)
WORDS = "the quick brown fox jumps over lazy dog while reader waits patiently for page to appear and then turns it slowly again".split()
def paragraph():
    return "<p>" + " ".join(rng.choice(WORDS) for _ in range(rng.randint(30, 80))).capitalize() + ".</p>\n"
def text(size):
    parts, n = [], 0
    while n < size:
        p = paragraph(); parts.append(p); n += len(p)
    return "".join(parts)
def png(w, h):
    raw = b"".join(b"\x00" + bytes(rng.getrandbits(8) for _ in range(w * 3)) for _ in range(h))
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 1)) + chunk(b"IEND", b"")
def make(name, title, chapters, size, images=0):
    with zipfile.ZipFile(os.path.join(out, name), "w") as z:
        z.writestr(zipfile.ZipInfo("mimetype"), "application/epub+zip", compress_type=zipfile.ZIP_STORED)
        z.writestr("META-INF/container.xml", '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
        items = "".join(f'<item id="c{i}" href="c{i}.xhtml" media-type="application/xhtml+xml"/>' for i in range(chapters))
        items += "".join(f'<item id="i{i}" href="i{i}.png" media-type="image/png"/>' for i in range(images))
        spine = "".join(f'<itemref idref="c{i}"/>' for i in range(chapters))
        z.writestr("content.opf", f'<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">urn:{name}</dc:identifier><dc:title>{title}</dc:title><dc:creator>Test Author</dc:creator><dc:language>en</dc:language></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>{items}</manifest><spine>{spine}</spine></package>', compress_type=zipfile.ZIP_DEFLATED)
        links = "".join(f'<li><a href="c{i}.xhtml">Chapter {i+1}</a></li>' for i in range(chapters))
        z.writestr("nav.xhtml", f'<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>nav</title></head><body><nav epub:type="toc"><ol>{links}</ol></nav></body></html>', compress_type=zipfile.ZIP_DEFLATED)
        for i in range(chapters):
            pic = f'<img src="i{i % images}.png" alt=""/>' if images and i % (chapters // images or 1) == 0 else ""
            z.writestr(f"c{i}.xhtml", f'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>c{i}</title></head><body><h1>Chapter {i+1}</h1>{pic}{text(size)}</body></html>', compress_type=zipfile.ZIP_DEFLATED)
        for i in range(images):
            z.writestr(f"i{i}.png", png(600, 400), compress_type=zipfile.ZIP_STORED)
make("open-small.epub", "OPEN small", 6, 5_000)
make("open-novel.epub", "OPEN novel", 40, 12_000)
make("open-big.epub", "OPEN big", 300, 20_000, images=12)
make("open-longchapter.epub", "OPEN longchapter", 1, 900_000)
