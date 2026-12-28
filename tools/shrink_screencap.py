"""把 adb exec-out screencap 的 raw RGBA 输出缩放成小 PNG，便于查看真机截图。

用法: python tools/shrink_screencap.py <raw_file> <out_png> [scale]
"""
import binascii
import struct
import sys
import zlib


def main():
    src, dst = sys.argv[1], sys.argv[2]
    scale = int(sys.argv[3]) if len(sys.argv) > 3 else 2
    raw = open(src, "rb").read()
    w, h, fmt = struct.unpack("<III", raw[:12])
    px = raw[12:]
    sw, sh = w // scale, h // scale
    stride = w * 4
    rows = bytearray()
    for y in range(0, h, scale):
        row = px[y * stride:(y + 1) * stride]
        line = bytearray([0])
        for x in range(0, w, scale):
            line += row[x * 4:x * 4 + 4]
        rows += line

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", binascii.crc32(tag + data) & 0xffffffff)

    png = (b"\x89PNG\r\n\x1a\n"
           + chunk(b"IHDR", struct.pack(">IIBBBBB", sw, sh, 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(bytes(rows), 6))
           + chunk(b"IEND", b""))
    open(dst, "wb").write(png)
    print("raw", w, h, "fmt", fmt, "->", sw, sh, "png bytes", len(png))


if __name__ == "__main__":
    main()
