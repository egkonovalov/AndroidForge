from pathlib import Path
from PIL import Image
import io

converted = []
for path in Path("decoded/res").rglob("*.png"):
    data = path.read_bytes()
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        with Image.open(io.BytesIO(data)) as image:
            image.convert("RGBA" if "A" in image.getbands() else "RGB").save(path, format="PNG")
        converted.append(str(path))
print(f"Converted {len(converted)} WebP payload(s) stored with .png names to real PNG.")
for name in converted:
    print("Converted:", name)
