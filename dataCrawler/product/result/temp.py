import json
import re
from pathlib import Path
from typing import Any


def parse_price_to_int(value: Any) -> Any:
    if isinstance(value, (int, float)):
        return int(value)
    if value is None:
        return 0
    if not isinstance(value, str):
        return 0

    digits = re.sub(r"\D", "", value)
    if not digits:
        return 0
    return int(digits)


def normalize_prices(data: Any) -> Any:
    if isinstance(data, list):
        return [normalize_prices(item) for item in data]

    if isinstance(data, dict):
        normalized_dict = {}
        for key, value in data.items():
            if key == "price":
                normalized_dict[key] = parse_price_to_int(value)
            else:
                normalized_dict[key] = normalize_prices(value)
        return normalized_dict

    return data


def is_youtube_image(url: Any) -> bool:
    if not isinstance(url, str):
        return False

    lowered = url.lower()
    return (
        "img.youtube.com" in lowered
        or "i.ytimg.com" in lowered
        or "youtube.com/vi/" in lowered
    )


def extract_first_video_url(value: Any) -> str:
    if not isinstance(value, list) or not value:
        return ""

    first_video = value[0]
    if isinstance(first_video, dict):
        first_url = first_video.get("url")
        if isinstance(first_url, str) and first_url.strip():
            return first_url.strip()
        return ""

    if isinstance(first_video, str) and first_video.strip():
        return first_video.strip()

    return ""


def normalize_media(data: Any) -> Any:
    if isinstance(data, list):
        return [normalize_media(item) for item in data]

    if isinstance(data, dict):
        normalized_dict = {}
        derived_video_url = ""
        had_videos_field = False
        for key, value in data.items():
            if key == "images" and isinstance(value, list):
                normalized_dict[key] = [
                    image for image in value if not is_youtube_image(image)
                ]
            elif key == "videos":
                had_videos_field = True
                derived_video_url = extract_first_video_url(value)
            else:
                normalized_dict[key] = normalize_media(value)
        if had_videos_field:
            normalized_dict["videoURL"] = derived_video_url
        return normalized_dict

    return data


def main() -> None:
    base_dir = Path(__file__).resolve().parent
    result_path = base_dir / "result.json"

    with result_path.open("r", encoding="utf-8") as infile:
        data = json.load(infile)

    normalized = normalize_media(normalize_prices(data))

    with result_path.open("w", encoding="utf-8") as outfile:
        json.dump(normalized, outfile, ensure_ascii=False, indent=2)

    print(f"Updated prices and media in: {result_path}")


if __name__ == "__main__":
    main()
