# HisnLabs Tajweed v2 (int8)

The app's speech model: it listens to the recordings, to say when each word is recited, and to the reader
reciting, to go over how they said it. The app fetches it from here once, the first time a recording is to be
listened to or a recitation checked, and keeps it on the phone.

There are two files. `model-int8.onnx` is the model as its makers published it, which versions of the app up
to 1.101 fetch. `model-int8-weight.onnx` is the one the app fetches now: the same model with one output more
(see below).

| | |
|---|---|
| What it is | A Whisper-base encoder with a CTC head that writes a recitation in the Quran phonetic script, a long vowel once per count, with signs for a hidden nun, a nun turned to a mim and the echo of a qalqalah |
| Made by | HisnLabs (HISNLABS CYBER AI - FZCO) |
| From | <https://huggingface.co/Hisnlabs/tajweed-v2>, file `onnx/model-int8.onnx`, unchanged |
| Size | 23,173,931 bytes |
| SHA-256 | `79cca1a2fc7ef81e325a3071a5f26cfec69203ef2c63177549065cdc1022c373` |
| Licence | Apache-2.0 ([text](../../licenses/Apache-2.0.txt)) |

Its makers credit: the encoder of [tarteel-ai/whisper-base-ar-quran](https://huggingface.co/tarteel-ai/whisper-base-ar-quran)
(Apache-2.0) as its base; the labels of [Quran Muaalem](https://huggingface.co/obadx/muaalem-model-v3_2) as its
teacher; [quran-transcript](https://github.com/obadx/quran-transcript) (MIT) as its phonetizer; and recitations
from everyayah.com and the RetaSy quranic_audio_dataset.

## `model-int8-weight.onnx`: the same model, with a second output

The published ONNX file gives one thing: what was said, in the phonetic script. The model's full weights
(`model.safetensors` in the same Hugging Face repository) have ten more outputs on the same inner layer, one of
them for whether each sound is heavy or light (`heads.tafkheem_or_taqeeq`: one 512-to-4 linear layer, for
nothing, heavy, light and slightly heavy). This file is `model-int8.onnx` with that one layer added as a second
output named `weight`, read from the layer `/layer_norm/LayerNormalization_output_0`. Nothing else is changed:
the first output is the same to the last bit.

| | |
|---|---|
| Changed by | this project, with [`tools/make_weight_model.py`](../../tools/make_weight_model.py): `python tools/make_weight_model.py model-int8.onnx model.safetensors model-int8-weight.onnx` |
| What was added | two numbers tables (2,052 numbers, taken unchanged from HisnLabs' `model.safetensors`) and two steps, a multiplication and an addition |
| Size | 23,182,387 bytes |
| SHA-256 | `9a2e7de15002086b9fb5e7d16ebe8a127f2ffcddae04ad53488d5e9c6ee3009b` |
| Licence | Apache-2.0, as the model it is made from |

It is used for one thing: telling a ر that should be heavy and was said light (see the app's README, under
"Reciting to the phone").

The model's own card says it can be wrong, that it is an aid for self-study and review, and that it does not
replace a qualified teacher. The app says the same on the screen that uses it.
