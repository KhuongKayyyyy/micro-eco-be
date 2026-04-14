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


def main() -> None:
    base_dir = Path(__file__).resolve().parent
    result_path = base_dir / "result.json"

    with result_path.open("r", encoding="utf-8") as infile:
        data = json.load(infile)

    normalized = normalize_prices(data)

    with result_path.open("w", encoding="utf-8") as outfile:
        json.dump(normalized, outfile, ensure_ascii=False, indent=2)

    print(f"Updated prices in: {result_path}")


if __name__ == "__main__":
    main()
