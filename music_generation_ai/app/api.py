import contextlib
import os
import re
import secrets
import tempfile
from datetime import datetime

import pretty_midi
from dotenv import load_dotenv
from fastapi import APIRouter, Depends, File, Form, Header, HTTPException, UploadFile
from fastapi.responses import FileResponse
from music21.midi.translate import midiStringToStream

from app.inference import generate, nhan_generate_melody
from app.model import roll_generate_melody, roll_load_model_and_mapping
from app.utils import (
    RESULTS_DIR,
    hoang_create_midi,
    roll_encode_song,
    roll_save_melody_with_midi,
    roll_save_melody_without_midi,
)

load_dotenv()
API_KEY = os.getenv("AI_API_KEY", "")
if not API_KEY:
    raise RuntimeError("AI_API_KEY is not set. Copy .env.example to .env and fill it in.")


def require_api_key(x_api_key: str = Header(default="")):
    """Only the backend may call this service."""
    if not secrets.compare_digest(x_api_key.encode(), API_KEY.encode()):
        raise HTTPException(status_code=401, detail="Invalid API key")


router = APIRouter(dependencies=[Depends(require_api_key)])


def _safe_name(value: str) -> str:
    """Keep client-supplied text from changing the output directory."""
    return re.sub(r"[^\w-]", "_", value)[:100] or "unknown"


def _result(file_name: str) -> dict:
    return {"filename": file_name}


def _save_upload(file: UploadFile) -> str:
    """Store the upload under a random name; the caller deletes it."""
    fd, path = tempfile.mkstemp(suffix=".mid")
    with os.fdopen(fd, "wb") as f:
        f.write(file.file.read())
    return path


# The handlers are plain functions so that FastAPI runs the slow model calls in
# its thread pool instead of blocking the event loop.
@router.post("/nhan-gen-melody-with-midi-multitone")
def nhan_create_melody(file: UploadFile = File(...)):
    upload_path = _save_upload(file)
    generated_path = upload_path + ".generated.mid"
    try:
        try:
            input_midi = pretty_midi.PrettyMIDI(upload_path)
        except Exception as e:
            raise HTTPException(status_code=422, detail="Cannot read the MIDI file") from e

        _, melody_midi = nhan_generate_melody(upload_path, Note_Count=100)
        melody_midi.write("midi", fp=generated_path)

        # Add the generated melody on top of the uploaded song
        input_midi.instruments.extend(pretty_midi.PrettyMIDI(generated_path).instruments)

        current_time = datetime.now().strftime("%Y-%m-%d_%H-%M-%S-%f")
        source_name = _safe_name(os.path.splitext(file.filename or "")[0])
        file_name = f"generated_{current_time}_{source_name}_melody_multitone.midi"
        os.makedirs(RESULTS_DIR, exist_ok=True)
        input_midi.write(os.path.join(RESULTS_DIR, file_name))
        return _result(file_name)
    finally:
        for path in (upload_path, generated_path):
            # music21 keeps the file open when it cannot parse it, which blocks the removal on Windows
            with contextlib.suppress(OSError):
                os.remove(path)


@router.post("/hoang-gen-melody-without-midi-multitone")
def hoang_create_melody():
    _, file_name = hoang_create_midi(generate())
    return _result(file_name)


@router.post("/roll-gen-melody-without-midi-monotone")
def roll_create_melody1(username: str = Form(...)):
    model, mappings = roll_load_model_and_mapping()
    seed = "67 _ 67 _ 67 _ _ 65 64 _ 64 _ 64 _ _"
    melody = roll_generate_melody(model, mappings, seed, num_steps=1500, max_sequence_length=2000, temperature=0.5, sequence_length=64)
    file_name, _ = roll_save_melody_without_midi(melody, _safe_name(username))
    return _result(file_name)


@router.post("/roll-gen-melody-with-midi-monotone")
def roll_create_melody2(username: str = Form(...), file: UploadFile = File(...)):
    try:
        encoded_seed = roll_encode_song(midiStringToStream(file.file.read()))
    except Exception as e:
        raise HTTPException(status_code=422, detail="Cannot read the MIDI file") from e

    model, mappings = roll_load_model_and_mapping()
    unknown = sorted({symbol for symbol in encoded_seed.split() if symbol not in mappings})
    if unknown:
        raise HTTPException(status_code=422, detail=f"Notes not supported by the model: {', '.join(unknown)}")

    melody = roll_generate_melody(model, mappings, encoded_seed, num_steps=2000, max_sequence_length=2400, temperature=0.5, sequence_length=64)
    file_name, _ = roll_save_melody_with_midi(melody, _safe_name(username))
    return _result(file_name)


@router.get("/results/{filename}")
def download_page(filename: str):
    # Reject names that point outside the results directory
    if filename != os.path.basename(filename) or "\\" in filename or filename in (".", ".."):
        raise HTTPException(status_code=404, detail="File not found")
    if not filename.endswith(".midi"):
        filename += ".midi"
    file_path = os.path.join(RESULTS_DIR, filename)
    if not os.path.isfile(file_path):
        raise HTTPException(status_code=404, detail="File not found")
    return FileResponse(file_path, media_type="audio/midi", filename=filename)
