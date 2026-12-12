import sys
import types

from training import train_detector


def test_training_keeps_best_checkpoint_out_of_inference_weights(tmp_path, monkeypatch, capsys):
    data_root = tmp_path / "data"
    project_root = tmp_path / "project"
    inference_weights = tmp_path / "production" / "detector.pt"
    inference_weights.parent.mkdir()
    inference_weights.write_bytes(b"production")
    checkpoint = project_root / "runs" / "detect" / "corn_detector" / "weights" / "best.pt"

    class FakeModel:
        trainer = None

        def __init__(self, weights):
            self.weights = weights

        def train(self, **kwargs):
            assert kwargs["project"] == str(project_root / "runs" / "detect")
            checkpoint.parent.mkdir(parents=True)
            checkpoint.write_bytes(b"nine-class checkpoint")
            return types.SimpleNamespace(save_dir=checkpoint.parent.parent)

    monkeypatch.setattr(train_detector.config, "DATA_DIR", data_root)
    monkeypatch.setattr(train_detector.config, "PROJECT_ROOT", project_root)
    monkeypatch.setattr(train_detector.config, "DETECTOR_WEIGHTS", inference_weights)
    monkeypatch.setattr(sys, "argv", ["train_detector.py"])
    monkeypatch.setitem(sys.modules, "ultralytics", types.SimpleNamespace(YOLO=FakeModel))

    train_detector.main()

    assert inference_weights.read_bytes() == b"production"
    assert checkpoint.read_bytes() == b"nine-class checkpoint"
    assert f"Best checkpoint: {checkpoint}" in capsys.readouterr().out
