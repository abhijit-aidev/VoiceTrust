#!/usr/bin/env python3
"""
Exports an official clovaai/aasist PyTorch checkpoint (MIT License) to ONNX (opset 13)
for Android ONNX Runtime Mobile (app/src/main/assets/models/aasist.onnx).

Usage:
  1. Clone https://github.com/clovaai/aasist and download weights/AASIST.pth
  2. Run:
     PYTHONPATH=/path/to/aasist python3 tools/export_aasist_onnx.py \
       --checkpoint /path/to/aasist/models/weights/AASIST.pth \
       --config /path/to/aasist/config/AASIST.conf \
       --output app/src/main/assets/models/aasist.onnx
"""

import argparse
import json
from pathlib import Path
import torch


def main() -> None:
    parser = argparse.ArgumentParser(description="Export clovaai/aasist to ONNX for VoiceTrust AI")
    parser.add_argument("--checkpoint", required=True, help="Path to AASIST.pth or AASIST-L.pth")
    parser.add_argument("--config", required=True, help="Path to AASIST.conf or AASIST-L.conf")
    parser.add_argument(
        "--output",
        default="app/src/main/assets/models/aasist.onnx",
        help="Destination ONNX file path",
    )
    args = parser.parse_args()

    from models.AASIST import Model  # Provided by clovaai/aasist repository

    with open(args.config, "r", encoding="utf-8") as cfg_file:
        config = json.load(cfg_file)

    model_cfg = config["model_config"]
    model = Model(model_cfg)
    state_dict = torch.load(args.checkpoint, map_location="cpu")
    model.load_state_dict(state_dict)
    model.eval()

    # AASIST forward() returns (last_hidden, output_logits); wrap to expose [batch, 2] logits only.
    class AasistLogitsOnlyWrapper(torch.nn.Module):
        def __init__(self, inner: torch.nn.Module) -> None:
            super().__init__()
            self.inner = inner

        def forward(self, waveform: torch.Tensor) -> torch.Tensor:
            _, logits = self.inner(waveform)
            return logits

    wrapped = AasistLogitsOnlyWrapper(model).eval()
    nb_samp = int(model_cfg.get("nb_samp", 64600))
    dummy_input = torch.zeros(1, nb_samp, dtype=torch.float32)

    output_path = Path(args.output)
    output_path.parent.mkdir(parents=True, exist_ok=True)

    torch.onnx.export(
        wrapped,
        dummy_input,
        str(output_path),
        export_params=True,
        opset_version=13,
        do_constant_folding=True,
        input_names=["waveform"],
        output_names=["logits"],
        dynamic_axes={"waveform": {0: "batch_size"}, "logits": {0: "batch_size"}},
    )
    print(f"Exported AASIST ONNX model to {output_path} with input [1, {nb_samp}] -> output [1, 2].")


if __name__ == "__main__":
    main()
