"""YourMT3+ (YPTF.MoE+Multi, noPS) transcription to the truth note format.

Run with data/listen/envs/yourmt3/bin/python; the code and checkpoint live in ~/models/yourmt3.
    ymt3.py <wav>...   writes data/listen/truth/yourmt3/<stem>.json
"""
import os
import sys
import time

HOME = os.path.expanduser("~/models/yourmt3")
sys.path.insert(0, os.path.join(HOME, "amt/src"))
sys.path.insert(0, HOME)
sys.path.insert(0, os.path.dirname(__file__))

import soundfile
import torch
import torchaudio

import notefile

CHECKPOINT = "mc13_256_g4_all_v7_mt3f_sqr_rms_moe_wf4_n8k2_silu_rope_rp_b36_nops@last.ckpt"
ARGS = [CHECKPOINT, '-p', '2024', '-tk', 'mc13_full_plus_256', '-dec', 'multi-t5',
        '-nl', '26', '-enc', 'perceiver-tf', '-sqr', '1', '-ff', 'moe',
        '-wf', '4', '-nmoe', '8', '-kmoe', '2', '-act', 'silu', '-epe', 'rope',
        '-rp', '1', '-ac', 'spec', '-hop', '300', '-atc', '1', '-pr', '16']


def load():
    cwd = os.getcwd()
    os.chdir(HOME)
    try:
        from model_helper import load_model_checkpoint
        model = load_model_checkpoint(args=ARGS, device="cpu")
    finally:
        os.chdir(cwd)
    return model.to("cuda")


def transcribe(model, wav):
    from utils.audio import slice_padded_array
    from utils.note2event import mix_notes
    from utils.event2note import merge_zipped_note_events_and_ties_to_notes
    samples, sr = soundfile.read(wav, dtype="float32", always_2d=True)
    audio = torch.from_numpy(samples.mean(axis=1)).unsqueeze(0)
    audio = torchaudio.functional.resample(audio, sr, model.audio_cfg['sample_rate'])
    frames = model.audio_cfg['input_frames']
    segments = slice_padded_array(audio, frames, frames)
    segments = torch.from_numpy(segments.astype('float32')).to("cuda").unsqueeze(1)
    with torch.autocast("cuda", dtype=torch.float16):
        tokens, _ = model.inference_file(bsz=8, audio_segments=segments)
    starts = [frames * i / model.audio_cfg['sample_rate'] for i in range(segments.shape[0])]
    channels = []
    for ch in range(model.task_manager.num_decoding_channels):
        zipped, _, _ = model.task_manager.detokenize_list_batches(
            [arr[:, ch, :] for arr in tokens], starts, return_events=True)
        notes, _ = merge_zipped_note_events_and_ties_to_notes(zipped)
        channels.append(notes)
    out = []
    for n in mix_notes(channels):
        name = "drums" if n.is_drum else notefile.program_name(n.program)
        out.append((n.onset, n.offset, n.pitch, name))
    return out


if __name__ == "__main__":
    model = load()
    for wav in sys.argv[1:]:
        t = time.time()
        notes = transcribe(model, wav)
        notefile.write("yourmt3", wav, notes, time.time() - t)
