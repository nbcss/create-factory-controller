#!/usr/bin/env -S uv run --script

# Export images and corresponding mcmeta files from Aseprite files. Exports are defined in the user-data of each slice and frame tag, according to YAML schema:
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
        color:
          type: integer
          description: Set all non-transparent pixels to this color, preserving only alpha.
          minimum: 0
          maximum: 0xffffff
        tile_size:
          type: array
          description: Assume the image (or center tile if 9-sliced) consists of tiles of this size, crop the image or center tile to it. Available only to slices.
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

import argparse
import inspect
import json
import subprocess
import sys
from pathlib import Path
from tempfile import NamedTemporaryFile
from typing import TextIO

from PIL import Image
from ruamel.yaml import YAML


class AsepriteExporter:
    def __init__(
        self,
        *,
        prefix: Path = Path(__file__).parents[1] / "src/main/resources/assets/createfactorycontroller/textures",
        force: bool = False,
        list_exports: bool = False,
        aseprite_bin: str = "aseprite",
        optipng_bin: str = "optipng",
        log: TextIO | None = sys.stdout,
    ):
        self.prefix = prefix
        self.force = force
        self.list_exports = list_exports
        self.aseprite_bin = aseprite_bin
        self.optipng_bin = optipng_bin
        self.log = log

    def open(self, path: Path) -> "AsepriteExporterFile":
        return AsepriteExporterFile(self, path)

    @staticmethod
    def _set_color(image: Image.Image, color: int | None) -> Image.Image:
        """Recolor pixels with nonzero alpha, preserving their alpha values."""
        if color is None:
            return image
        if not 0 <= color <= 0xffffff:
            raise ValueError(f"Invalid color 0x{color:06x}")

        alpha = image.getchannel("A")
        mask = alpha.point(lambda value: 255 if value else 0)
        result = image.copy()
        result.paste(f"#{color:06x}", (0, 0), mask)
        result.putalpha(alpha)
        return result

    @staticmethod
    def _tile_crop(image: Image.Image, center: dict[str, int] | None, tile_size: list[int] | None) -> tuple[Image.Image, dict | None]:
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

    def _run_aseprite(self, *args) -> dict:
        result = subprocess.run(
            [self.aseprite_bin, "--batch", "--data=", *args],
            check=True,
            stdout=subprocess.PIPE,
        )
        return json.loads(result.stdout)["meta"]

    def _save_image(self, file_path: Path, image: Image.Image) -> bool:
        # Skip writing the image if the existing file contains identical pixels.
        if not self.force and file_path.exists():
            with Image.open(file_path) as existing_image:
                if existing_image.size == image.size and existing_image.convert("RGBA").tobytes() == image.tobytes():
                    return False

        file_path.parent.mkdir(parents=True, exist_ok=True)
        image.save(file_path)

        subprocess.run([self.optipng_bin, "-quiet", file_path], check=True)
        return True

    def _save_mcmeta(self, file_path: Path, *, scaling: dict) -> bool:
        mcmeta = json.loads(file_path.read_text()) if file_path.exists() else {}
        gui = mcmeta.setdefault("gui", {})
        if gui.get("scaling") != scaling:
            gui["scaling"] = scaling
            file_path.write_text(json.dumps(mcmeta, indent=4) + "\n")
            return True
        else:
            return False

    def _print(self, *args) -> None:
        print(*args, file=self.log)


class AsepriteExporterFile:
    def __init__(
        self,
        exporter: AsepriteExporter,
        path: Path,
    ):
        self.exporter = exporter
        self.path = path

        self._metadata = self.exporter._run_aseprite("--list-slices", "--list-tags", "--list-layers", "--all-layers", self.path)

    def run(self) -> None:
        yaml = YAML(typ="safe")

        for key, export_func in (("slices", self._slice_export), ("frameTags", self._frame_tag_export)):
            for source in self._metadata[key]:
                userdata = yaml.load(source.get("data", ""))
                if not isinstance(userdata, dict):
                    continue
                for export in userdata.get("export", []):
                    self.exporter._print(export["name"])
                    if not self.exporter.list_exports:
                        export_func(source, export)

    def _slice_export(self, sprite_slice: dict, export: dict) -> None:
        """Export one export definition in a slice."""
        self._validate_export_name(export["name"])
        self._check_layers_exist(export["layers"])
        export_path = self.exporter.prefix / export["name"]

        # Use the first frame in which the slice exists.
        slice_key: dict = sprite_slice["keys"][0]

        # Export image with Aseprite.
        with NamedTemporaryFile(suffix=".png") as temp_file:
            self.exporter._run_aseprite(
                *[arg for layer in export["layers"] for arg in ("--layer", layer)],
                "--slice", sprite_slice["name"],
                "--frame-range", f"{slice_key['frame']},{slice_key['frame']}",
                self.path,
                "--save-as", temp_file.name,
            )
            with Image.open(temp_file) as temp_image:
                image = temp_image.convert("RGBA")

        # Postprocess and calculate scaling.
        image = self.exporter._set_color(image, export.get("color"))
        image, scaling = self.exporter._tile_crop(image, slice_key.get("center"), export.get("tile_size"))

        # Save image.
        saved = self.exporter._save_image(export_path, image)
        self.exporter._print(f"  {'Done' if saved else 'Skipped'}")

        # Update mcmeta if needed.
        if scaling:
            mcmeta_name = export["name"] + ".mcmeta"
            self.exporter._print(mcmeta_name)

            mcmeta_path = self.exporter.prefix / mcmeta_name
            saved = self.exporter._save_mcmeta(mcmeta_path, scaling=scaling)
            self.exporter._print(f"  {'Done' if saved else 'Skipped'}")

    def _frame_tag_export(self, frame_tag: dict, export: dict) -> None:
        """Export one export definition in a frame tag."""
        self._validate_export_name(export["name"])
        self._check_layers_exist(export["layers"])
        export_path = self.exporter.prefix / export["name"]

        # Export animation sheet with Aseprite.
        with NamedTemporaryFile(suffix=".png") as temp_file:
            self.exporter._run_aseprite(
                *[arg for layer in export["layers"] for arg in ("--layer", layer)],
                "--tag", frame_tag["name"],
                self.path,
                "--sheet-type", "vertical",
                "--sheet", temp_file.name,
            )
            with Image.open(temp_file) as temp_image:
                image = temp_image.convert("RGBA")

        # Postprocess.
        image = self.exporter._set_color(image, export.get("color"))

        # Save image.
        saved = self.exporter._save_image(export_path, image)
        self.exporter._print(f"  {'Done' if saved else 'Skipped'}")

    def _validate_export_name(self, name: str) -> None:
        path = Path(name)
        if path.is_absolute() or ".." in path.parts:
            raise ValueError(f"Invalid export name: {name}")

    def _check_layers_exist(self, layers: list[str]) -> None:
        """Check the existence of exported layers. This is needed because Aseprite silently ignores unknown --layer arguments."""
        # Aseprite lists groups before their children, but only reports each layer's immediate parent.
        group_paths: dict[str, str] = {}
        paths: set[str] = set()
        for entry in self._metadata["layers"]:
            name = entry["name"]
            group = entry.get("group")
            path = f"{group_paths.get(group, group)}/{name}" if group is not None else name
            if "opacity" not in entry:  # Only groups omit opacity.
                group_paths[name] = path
            paths.add(path)

        for layer in layers:
            if layer not in paths:
                raise ValueError(f"Unknown layer {layer!r}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Export images and corresponding mcmeta files from Aseprite files.")
    parser.add_argument("files", metavar="file", type=Path, nargs="+")
    parser.add_argument("--prefix", type=Path, help="Path prefix of exported files")
    parser.add_argument("-f", "--force", action="store_true", help="Update the output image even if it is pixel-identical to the existing file")
    parser.add_argument("-l", "--list-exports", action="store_true", help="List export names and exit")
    parser.add_argument("--aseprite-bin", help="Path to Aseprite executable")
    parser.add_argument("--optipng-bin", help="Path to optipng executable")
    parser.set_defaults(**{
        name: param.default
        for name, param in inspect.signature(AsepriteExporter).parameters.items()
        if param.default is not inspect.Parameter.empty
    })

    args = vars(parser.parse_args())
    files = args.pop("files")
    exporter = AsepriteExporter(**args)
    for file in files:
        exporter.open(file).run()
