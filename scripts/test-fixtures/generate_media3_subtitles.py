"""Generate tiny, self-authored Matroska subtitle fixtures; no external media/tools required."""

from pathlib import Path
import struct
import zlib
import subprocess
import tempfile
import argparse


def element(identifier, data):
    id_bytes = identifier.to_bytes((identifier.bit_length() + 7) // 8, "big")
    length = next(n for n in range(1, 9) if len(data) < (1 << (7 * n)) - 1)
    return id_bytes + (len(data) | (1 << (7 * length))).to_bytes(length, "big") + data


def number(identifier, value):
    return element(identifier, value.to_bytes(max(1, (value.bit_length() + 7) // 8), "big"))


def fixture(mode):
    header = (
        "[Script Info]\nScriptType: v4.00+\nPlayResX: 640\nPlayResY: 360\n"
        "[V4+ Styles]\nFormat: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, "
        "OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, "
        "Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n"
        "Style: Default,Roboto,32,&H00FFFFFF,&H000000FF,&H00000000,&H80000000,0,0,0,0,"
        "100,100,0,0,1,2,0,2,10,10,20,1\n[Events]\n"
        "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n"
    ).encode()
    encoding = b""
    if mode != "plain":
        algorithm = number(0x4254, 0) if mode == "zlib-explicit" else b""
        encoding = element(0x6D80, element(0x6240, element(0x5034, algorithm)))
    tracks = b""
    blocks = b""
    for track_id, title, chinese in ((1, "简体 CHS", "简体"), (2, "繁體 CHT", "繁體")):
        tracks += element(0xAE, number(0xD7, track_id) + number(0x73C5, track_id) +
                          number(0x83, 17) + number(0x88, int(track_id == 1)) +
                          element(0x536E, title.encode()) + element(0x22B59C, b"zho") +
                          element(0x86, b"S_TEXT/ASS") + element(0x63A2, header) + encoding)
        for index, (start, duration, text) in enumerate(((0, 1000, "Before seek"), (3000, 1000, "After seek"))):
            packet = f"{index},0,Default,,0,0,0,,{text} {chinese}".encode()
            if mode != "plain":
                packet = zlib.compress(packet)
            block = bytes([0x80 | track_id]) + struct.pack(">hB", start, 0) + packet
            blocks += element(0xA0, element(0xA1, block) + number(0x9B, duration))
    info = number(0x2AD7B1, 1_000_000) + element(0x4489, struct.pack(">d", 5000.0))
    ebml = number(0x4286, 1) + number(0x42F7, 1) + number(0x42F2, 4) + number(0x42F3, 8)
    ebml += element(0x4282, b"matroska") + number(0x4287, 4) + number(0x4285, 2)
    return element(0x1A45DFA3, ebml) + element(
        0x18538067, element(0x1549A966, info) + element(0x1654AE6B, tracks) +
        element(0x1F43B675, number(0xE7, 0) + blocks))


def children(data):
    """Read complete EBML elements; generated inputs contain no unknown-sized children."""
    offset = 0
    while offset < len(data):
        start = offset
        id_size = next(n for n in range(1, 5) if data[offset] & (0x80 >> (n - 1)))
        identifier = int.from_bytes(data[offset:offset + id_size], "big")
        offset += id_size
        size_size = next(n for n in range(1, 9) if data[offset] & (0x80 >> (n - 1)))
        size = int.from_bytes(data[offset:offset + size_size], "big") & ((1 << (size_size * 7)) - 1)
        offset += size_size
        if size == (1 << (size_size * 7)) - 1:
            size = len(data) - offset
        assert offset + size <= len(data), (identifier, size)
        yield identifier, data[offset:offset + size]
        offset += size


def recovery_fixtures(ffmpeg, target):
    """Real AVC/AAC, good/bad/good ASS, with both public block paths."""
    with tempfile.TemporaryDirectory() as temporary:
        base = Path(temporary) / "av.mkv"
        subprocess.run([ffmpeg, "-v", "error", "-f", "lavfi", "-i", "color=c=black:s=64x64:r=10:d=6",
                        "-f", "lavfi", "-i", "sine=frequency=440:duration=6", "-c:v", "libx264",
                        "-preset", "ultrafast", "-g", "10", "-c:a", "aac", "-b:a", "32k", str(base)], check=True)
        top = list(children(base.read_bytes()))
    subtitle_header = (
        "[Script Info]\nScriptType: v4.00+\n[V4+ Styles]\n"
        "Format: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, Alignment\n"
        "Style: Default,Roboto,32,&H00FFFFFF,&H00000000,2\n[Events]\n"
    ).encode()
    encoding = element(0x6D80, element(0x6240, element(0x5034, number(0x4254, 0))))
    subtitle_track = element(0xAE, number(0xD7, 3) + number(0x73C5, 3) + number(0x83, 17) + number(0x88, 1) +
                             element(0x86, b"S_TEXT/ASS") + element(0x63A2, subtitle_header) + encoding)
    for simple in (False, True):
        output = b""
        for identifier, payload in top:
            if identifier != 0x18538067:
                output += element(identifier, payload)
                continue
            segment = list(children(payload))
            cluster_times = [int.from_bytes(next(p for i, p in children(c) if i == 0xE7), "big")
                             for i, c in segment if i == 0x1F43B675]
            cluster_index = 0
            rewritten = b""
            for child_id, child in segment:
                if child_id in (0x114D9B74, 0x1C53BB6B, 0xBF):
                    continue  # Rewritten byte offsets invalidate SeekHead/Cues/CRC.
                if child_id == 0x1654AE6B:
                    child += subtitle_track
                if child_id == 0x1F43B675:
                    start = cluster_times[cluster_index]
                    end = cluster_times[cluster_index + 1] if cluster_index + 1 < len(cluster_times) else 10000
                    cluster_index += 1
                    child = b"".join(element(i, p) for i, p in children(child) if i not in (0xBF, 0xA7, 0xAB))
                    for index, time in enumerate((0, 2000, 4000)):
                        if not start <= time < end:
                            continue
                        text = f"{index},0,Default,,0,0,0,,{'Before damage' if index == 0 else 'Recovered subtitle'}".encode()
                        packet = b"invalid-zlib" if index == 1 else zlib.compress(text)
                        simple_bad_block = simple and index == 1
                        block = bytes([0x83]) + struct.pack(">hB", time - start, 0x80 if simple_bad_block else 0) + packet
                        child += element(0xA3, block) if simple_bad_block else element(0xA0, element(0xA1, block) + number(0x9B, 1000))
                rewritten += element(child_id, child)
            output += element(identifier, rewritten)
        (target / f"subtitle-recovery-{'simple' if simple else 'group'}.mkv").write_bytes(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--recovery-ffmpeg", help="Also generate real AVC/AAC recovery fixtures using this ffmpeg binary")
    args = parser.parse_args()
    target = Path(__file__).resolve().parents[2] / "player_component/src/androidTest/assets/media3"
    for mode in ("plain", "zlib-explicit", "zlib-default"):
        (target / f"subtitle-{mode}.mkv").write_bytes(fixture(mode))
    if args.recovery_ffmpeg:
        recovery_fixtures(args.recovery_ffmpeg, target)
