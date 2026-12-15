# Third-party notices

## Face re-identification model

`app/src/main/assets/intel0095_float32.tflite` is the TensorFlow Lite conversion of Intel Open Model Zoo's `face-reidentification-retail-0095` model, distributed by the `face_detection_tflite` project. The converted model is licensed under Apache License 2.0; a copy is in [THIRD_PARTY_LICENSE.txt](THIRD_PARTY_LICENSE.txt).

- Model source: https://github.com/hugocornellier/face_detection_tflite/releases/tag/models-v2
- Original model: https://github.com/openvinotoolkit/open_model_zoo/tree/master/models/intel/face-reidentification-retail-0095
- Model file SHA-256: `0dd1addf3b165e61b1f1a1a957eeeaf1b9ce0c33472d48faa52b92a4fc9a83a0`

The app uses the model locally to create a face embedding for 1:1 comparison. It does not upload camera frames or the embedding.
