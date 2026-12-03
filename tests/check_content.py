"""Validate the shared offline content and glTF packaging."""
import json
import math
import struct
from pathlib import Path
from unittest import TestCase, main

ASSETS = Path(__file__).resolve().parents[1] / "assets"
IDS = ["subway-plaza", "bodega-corner", "firehouse", "pocket-park",
       "brownstone-row", "rooftop-view"]


class ContentTests(TestCase):
    def test_waypoints_match_the_route(self):
        stops = json.loads((ASSETS / "waypoints.json").read_text())
        self.assertEqual([stop["id"] for stop in stops], IDS)
        self.assertEqual([stop["order"] for stop in stops], list(range(1, 7)))
        positions = set()
        for stop in stops:
            with self.subTest(stop=stop["id"]):
                for key in ("title", "description", "address", "kitPart"):
                    self.assertTrue(stop[key].strip())
                geo = stop["geo"]
                self.assertTrue(40.68 <= geo["lat"] <= 40.71)
                self.assertTrue(-74.02 <= geo["lng"] <= -73.97)
                self.assertEqual(geo["radiusM"], 40)
                scene = stop["scene"]
                for key in ("position", "lookAt"):
                    self.assertEqual(len(scene[key]), 3)
                    self.assertTrue(all(math.isfinite(n) for n in scene[key]))
                self.assertNotEqual(scene["position"], scene["lookAt"])
                positions.add(tuple(scene["position"]))
                if stop.get("audio"):
                    self.assertTrue((ASSETS / stop["audio"]).is_file())
        self.assertEqual(len(positions), 6)

    def test_city_is_self_contained_glb(self):
        binary = (ASSETS / "city.glb").read_bytes()
        magic, version, size, json_size, chunk = struct.unpack_from("<4sIII4s", binary)
        self.assertEqual((magic, version, size, chunk), (b"glTF", 2, len(binary), b"JSON"))
        model = json.loads(binary[20:20 + json_size])
        self.assertTrue(model["meshes"])
        for resource in model.get("images", []) + model["buffers"]:
            self.assertTrue("uri" not in resource or resource["uri"].startswith("data:"))


if __name__ == "__main__":
    main()
