"""Check isolated Forge gameplay reports against the catalog and merge their evidence."""

import csv
import sys
from pathlib import Path


MODES = ("off", "single", "all")


def read_results(path, expected):
    results = {}
    with path.open(encoding="utf-8-sig", newline="") as source:
        for row in csv.DictReader(source, delimiter="\t", quoting=csv.QUOTE_NONE):
            key = row["family"], row["id"], row["mode"]
            if key in results or key not in expected:
                raise ValueError(f"{path} unexpected or duplicate case {key}")
            if row["status"] not in ("PASS", "FAIL") or not row["evidence"].strip():
                raise ValueError(f"{path} missing result or evidence for {key}")
            results[key] = row
    return results


def main(root):
    catalog = Path(__file__).with_name("imbuements.tsv")
    with catalog.open(encoding="utf-8-sig", newline="") as source:
        pairs = [row[:3] for row in csv.reader(source, delimiter="\t") if row]
    expected = {(f, i, m) for f, _, i in pairs for m in MODES}
    if len(expected) != len(pairs) * len(MODES):
        raise ValueError("Duplicate family and imbuement in catalog")

    cases = read_results(root / "server.tsv", expected)
    cases.update(read_results(root / "client.tsv", expected - cases.keys()))
    missing = expected - cases.keys()
    if missing:
        raise ValueError(f"Missing cases {sorted(missing)}")

    with (root / "results.tsv").open("w", encoding="utf-8", newline="") as report:
        writer = csv.writer(report, delimiter="\t", lineterminator="\n")
        writer.writerow(["Family", "Target", "Imbuement", "Disabled", "Individual",
                         "All compatible", "Disabled evidence", "Individual evidence",
                         "All compatible evidence"])
        for family, item, power in pairs:
            rows = [cases[family, power, mode] for mode in MODES]
            writer.writerow([family, item, power] + [row["status"] for row in rows]
                            + [row["evidence"] for row in rows])

    suites = {"catalog": cases}
    redstone = {"OBSERVER", "PISTON", "STICKY_PISTON", "REDSTONE_LAMP"}
    extras = {
        "live": {(f, i) for f, _, i in pairs if f in redstone},
        "boats": {("BOAT", "wake_rider"), ("BOAT_WITH_CHEST", "wake_rider"),
                  ("BOAT", "portage")},
        "buckets": {("BUCKET", "decant"), ("BUCKET", "tempering")},
    }
    for name, subset in extras.items():
        keys = {(f, i, m) for f, i in subset for m in MODES}
        suites[name] = read_results(root / (name + ".tsv"), keys)
        if not keys or keys != suites[name].keys():
            raise ValueError(f"Incomplete {name} suite")

    failed = False
    for name, results in suites.items():
        failures = [k for k, v in results.items() if v["status"] == "FAIL"]
        print(f"{name} {len(results) - len(failures)}/{len(results)} passed")
        for key in failures:
            print("FAIL", *key, results[key]["evidence"])
            failed = True
    return int(failed)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: python tools/check_gameplay.py REPORT_DIRECTORY")
    sys.exit(main(Path(sys.argv[1])))
