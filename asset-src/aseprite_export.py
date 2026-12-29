#!/usr/bin/env -S uv run --script

# Export images and corresponding mcmeta files from Aseprite files. Exports are defined in the user-data of each slice, according to YAML schema:
"""
type: object
properties:
  export:
    type: array
    items:
      type: object
      description: Define an exported image.
      properties:
        name:
          type: string
          description: Name of the file relative to prefix.
        layers:
          type: array
          description: Layers to include.
          items: {type: string}
          minItems: 1
        tile_size:
          type: array
          description: Assume the image (or center tile if 9-sliced) consists of tiles of this size, crop the image or center tile to it.
          items: {type: integer, minimum: 1}
          minItems: 2
          maxItems: 2
      required: [name, layers]
"""

# /// script
# requires-python = ">=3.11"
# dependencies = [
#     "pillow>=13.0.0",
#     "ruamel.yaml>=0.18",
# ]
#
# tool.ty.project-manager.script = "uv"
# ///

from typing import TextIO, Optional
import sys
import argparse
import inspect
import json
import subprocess
from pathlib import Path
from tempfile import NamedTemporaryFile
from PIL import Image
from ruamel.yaml import YAML


class AsepriteExporter:
    def __init__(
        self,
        *,
        prefix: Path = Path(__file__).parents[1] / "src/main/resources/assets/createfactorycontroller/textures",
        force: bool = False,
        aseprite_bin: str = "aseprite",
        optipng_bin: str = "optipng",
        log: TextIO = sys.stdout,
    ):
        self.prefix = prefix
        self.force = force
        self.aseprite_bin = aseprite_bin
        self.optipng_bin = optipng_bin
        self.log = log

    def run(self, src_file: Path):
        yaml = YAML(typ="safe")
        metadata = self.run_aseprite("--list-slices", "--list-layers", src_file)

        for sprite_slice in metadata["slices"]:
            userdata = yaml.load(sprite_slice.get("data", ""))
            if not isinstance(userdata, dict):
                continue
            for export in userdata.get("export", []):
                self.export(src_file, metadata, sprite_slice, export)

    def export(self, src_file: Path, metadata: dict, sprite_slice: dict, export: dict):
        """Export one export definition."""
        name = Path(export["name"])
        if name.is_absolute() or ".." in name.parts:
            raise ValueError(f"Invalid export name: {name}")
        export_path = self.prefix / name
        print(name, file=self.log)

        # Use the first frame in which the slice exists.
        slice_key: dict = sprite_slice["keys"][0]

        # Check the existence of exported layers, because Aseprite silently ignores unknown --layer arguments.
        all_layers = {layer["name"] for layer in metadata["layers"]}
        for layer in export["layers"]:
            if layer.rsplit("/", 1)[-1] not in all_layers:
                raise ValueError(f"Unknown layer {layer!r}")

        # Export image with Aseprite.
        layer_args = [arg for layer in export["layers"] for arg in ("--layer", layer)]
        with NamedTemporaryFile(suffix=".png") as temp_file:
            self.run_aseprite(
                *layer_args,
                "--slice", sprite_slice["name"],
                src_file,
                "--save-as", temp_file.name,
            )
            with Image.open(temp_file) as temp_image:
                image = temp_image.convert("RGBA")

        # Postprocess and calculate scaling.
        image, scaling = self.tile_crop(image, slice_key.get("center"), export.get("tile_size"))

        # Skip writing the image if the existing file contains identical pixels.
        if self.force or not export_path.exists():
            write_image = True
        else:
            with Image.open(export_path) as existing_image:
                write_image = existing_image.size != image.size or existing_image.convert("RGBA").tobytes() != image.tobytes()

        # Write image to export path.
        if write_image:
            export_path.parent.mkdir(parents=True, exist_ok=True)
            image.save(export_path)
            print("  Done", file=self.log)
            subprocess.run([self.optipng_bin, "-quiet", export_path], check=True)
        else:
            print("  Skipped", file=self.log)

        # Update mcmeta if needed.
        if scaling:
            print(str(name) + ".mcmeta", file=self.log)
            mcmeta_path = export_path.with_name(export_path.name + ".mcmeta")
            mcmeta = json.loads(mcmeta_path.read_text()) if mcmeta_path.exists() else {}
            gui = mcmeta.setdefault("gui", {})
            if gui.get("scaling") != scaling:
                gui["scaling"] = scaling
                mcmeta_path.write_text(json.dumps(mcmeta, indent=4) + "\n")
                print("  Done")
            else:
                print("  Skipped")

    @staticmethod
    def tile_crop(image: Image.Image, center: Optional[dict[str, int]], tile_size: Optional[list[int]]) -> tuple[Image.Image, Optional[dict]]:
        """Crop image (or center in nine-slice) to one tile."""
        if not center and not tile_size:
            return image, None

        left = top = right = bottom = 0
        w, h = image.size
        if center:
            left, top = center["x"], center["y"]
            right = w - left - center["w"]
            bottom = h - top - center["h"]

        if tile_size:
            x, y = left + tile_size[0], top + tile_size[1]
            if x + right > w or y + bottom > h:
                raise ValueError(f"tile_size {tile_size} exceeds the available tile area")

            # Remove surplus columns and rows from the center and adjoining edges.
            cropped = image.crop((0, 0, x + right, y + bottom))
            if right:
                cropped.paste(image.crop((w - right, 0, w, y)), (x, 0))
            if bottom:
                cropped.paste(image.crop((0, h - bottom, x, h)), (0, y))
            if right and bottom:
                cropped.paste(image.crop((w - right, h - bottom, w, h)), (x, y))
            image = cropped

        scaling = {
            "type": "nine_slice" if center else "tile",
            "width": image.width,
            "height": image.height,
        }
        if center:
            scaling["border"] = {"top": top, "bottom": bottom, "left": left, "right": right}
        return image, scaling

    def run_aseprite(self, *args) -> dict:
        result = subprocess.run(
            [self.aseprite_bin, "--batch", "--data=", *args],
            check=True,
            stdout=subprocess.PIPE,
        )
        return json.loads(result.stdout)["meta"]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Export images and corresponding mcmeta files from Aseprite files.")
    parser.add_argument("files", metavar="file", type=Path, nargs="+")
    parser.add_argument("--prefix", type=Path, help="Path prefix of exported files")
    parser.add_argument("-f", "--force", action="store_true", help="Update the output image even if it is pixel-identical to the existing file",)
    parser.add_argument("--aseprite-bin", help="Path to Aseprite executable")
    parser.add_argument("--optipng-bin", help="Path to optipng executable")
    parser.set_defaults(**{
        name: param.default
        for name, param in inspect.signature(AsepriteExporter).parameters.items()
        if param.default is not inspect.Parameter.empty
    })

    args = vars(parser.parse_args())
    src_files = args.pop("files")
    exporter = AsepriteExporter(**args)
    for src_file in src_files:
        exporter.run(src_file)
