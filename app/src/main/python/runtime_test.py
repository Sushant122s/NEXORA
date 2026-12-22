import sys
import os
import sqlite3
import subprocess
import flask
from PIL import Image

def check(native_dir, files_dir):
    lines = [
        f"Python: {sys.version.split()[0]}"
    ]

    try:
        db = sqlite3.connect(":memory:")
        result = db.execute("SELECT 42").fetchone()[0]
        db.close()
        lines.append(f"SQLite: PASS ({result})")

        app = flask.Flask(__name__)
        lines.append("Flask: PASS")

        Image.new("RGB", (100, 100))
        lines.append("Pillow: PASS")

        ffmpeg = os.path.join(native_dir, "libacf_ffmpeg.so")
        ffprobe = os.path.join(native_dir, "libacf_ffprobe.so")
        output = os.path.join(files_dir, "standalone_test.mp4")

        env = os.environ.copy()
        env["LD_LIBRARY_PATH"] = native_dir

        def run(args):
            r = subprocess.run(
                args, env=env,
                capture_output=True,
                text=True, timeout=120
            )
            if r.returncode != 0:
                raise RuntimeError(r.stderr[-2000:])
            return r.stdout

        version = run([ffmpeg, "-version"])
        lines.append(version.splitlines()[0])
        lines.append("Embedded FFmpeg: PASS")

        run([
            ffmpeg, "-hide_banner",
            "-loglevel", "error", "-y",
            "-f", "lavfi",
            "-i", "testsrc2=size=480x854:rate=24",
            "-f", "lavfi",
            "-i", "sine=frequency=440",
            "-t", "5",
            "-c:v", "libx264",
            "-preset", "ultrafast",
            "-threads", "2",
            "-pix_fmt", "yuv420p",
            "-c:a", "aac",
            output
        ])

        lines.append("MP4 Rendering: PASS")

        info = run([
            ffprobe, "-v", "error",
            "-show_entries", "format=duration,size",
            output
        ])

        lines.append("Embedded FFprobe: PASS")
        lines.append(info)

        run([
            ffmpeg, "-v", "error", "-xerror",
            "-i", output, "-f", "null", "-"
        ])

        lines.append("Full Video Decode: PASS")
        lines.append("STANDALONE RENDER: SUCCESS")
        lines.append(output)

    except Exception as e:
        lines.append("FAILED: " + repr(e))

    return "\n".join(lines)
