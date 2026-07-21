"""Generate RUPTR's compact, completely on-device baseline query-risk model.

The model receives the 48 ephemeral features produced by ExplicitQueryFeatureExtractor
and performs one logistic-regression inference. It is a feasibility baseline, not a
claim of a broadly trained content model. Any replacement must be evaluated on a
reviewed, consented dataset before its threshold is changed.
"""

from pathlib import Path

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper


FEATURE_COUNT = 48
MODEL_PATH = Path(__file__).parents[1] / "app" / "src" / "main" / "assets" / "models" / "ruptr_query_risk.onnx"


def trigram_bucket(value: str) -> int:
    hash_value = 0x811C9DC5
    for character in value:
        hash_value ^= ord(character)
        hash_value = (hash_value * 0x01000193) & 0xFFFFFFFF
    return 12 + ((hash_value & 0x7FFFFFFF) % 36)


def build_weights() -> np.ndarray:
    weights = np.zeros((FEATURE_COUNT, 1), dtype=np.float32)
    weights[0, 0] = 0.12
    weights[1, 0] = 0.08
    weights[2, 0] = 7.1
    weights[3, 0] = 5.7
    weights[4, 0] = 1.2
    weights[5, 0] = 0.95
    weights[6, 0] = 0.65
    weights[7, 0] = 0.75
    weights[8, 0] = 0.85
    weights[9, 0] = -2.6
    weights[10, 0] = -2.4
    weights[11, 0] = -1.3

    # A compact character n-gram backstop catches selected vocabulary variants without
    # sending or persisting the original text.
    for trigram, weight in {
        "ero": 0.55, "rot": 0.40, "tic": 0.25, "nud": 1.2, "ude": 0.7,
        "hen": 1.1, "nta": 0.65, "tai": 0.55, "cam": 0.35, "fan": 0.25,
        "nsf": 0.45, "sfw": -0.25, "edu": -0.45, "med": -0.45,
    }.items():
        weights[trigram_bucket(trigram), 0] += weight
    return weights


def main() -> None:
    features = helper.make_tensor_value_info("features", TensorProto.FLOAT, [1, FEATURE_COUNT])
    score = helper.make_tensor_value_info("risk_score", TensorProto.FLOAT, [1, 1])
    weights = numpy_helper.from_array(build_weights(), name="weights")
    bias = numpy_helper.from_array(np.array([-5.25], dtype=np.float32), name="bias")
    graph = helper.make_graph(
        [
            helper.make_node("MatMul", ["features", "weights"], ["linear"], name="linear_risk"),
            helper.make_node("Add", ["linear", "bias"], ["logits"], name="apply_bias"),
            helper.make_node("Sigmoid", ["logits"], ["risk_score"], name="risk_probability"),
        ],
        "ruptr_query_risk",
        [features],
        [score],
        [weights, bias],
    )
    model = helper.make_model(graph, producer_name="RUPTR", opset_imports=[helper.make_opsetid("", 13)])
    model.ir_version = 9
    onnx.checker.check_model(model)
    MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
    onnx.save(model, MODEL_PATH)
    print(f"Wrote {MODEL_PATH} ({MODEL_PATH.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
