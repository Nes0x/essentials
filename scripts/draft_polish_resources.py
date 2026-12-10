import copy
import re
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

import ctranslate2
import sentencepiece as sp
from lxml import etree

root = Path("app/src/main/res")
parser = etree.XMLParser(remove_blank_text=True, strip_cdata=False)
base = etree.parse(str(root / "values/strings.xml"), parser)
polish_path = root / "values-pl/strings.xml"
polish = etree.parse(str(polish_path), parser)
source = {e.get("name"): e for e in base.getroot() if isinstance(e.tag, str) and e.get("translatable") != "false"}
existing = {e.get("name"): e for e in polish.getroot() if isinstance(e.tag, str)}

with ZipFile("/tmp/en-pl.argosmodel") as archive:
    archive.extractall("/tmp/en-pl")
model_dir = next(Path("/tmp/en-pl").rglob("model.bin")).parent
package_dir = model_dir.parent
print([str(p.relative_to(package_dir)) for p in package_dir.rglob("*") if p.is_file()], flush=True)
if (package_dir / "sentencepiece.model").exists():
    processor = sp.SentencePieceProcessor(model_file=str(package_dir / "sentencepiece.model"))
    encode = lambda value: processor.encode(value, out_type=str)
    decode = processor.decode
else:
    from sacremoses import MosesDetokenizer, MosesPunctNormalizer, MosesTokenizer
    from subword_nmt.apply_bpe import BPE
    tokenizer = MosesTokenizer(lang="en")
    detokenizer = MosesDetokenizer(lang="pl")
    normalizer = MosesPunctNormalizer(lang="en")
    with (package_dir / "bpe.model").open() as codes:
        bpe = BPE(codes)
    encode = lambda value: bpe.segment_tokens(tokenizer.tokenize(normalizer.normalize(value)))
    decode = lambda tokens: detokenizer.detokenize(" ".join(tokens).replace("@@ ", "").split(" "))
translator = ctranslate2.Translator(str(model_dir), intra_threads=4, compute_type="int8")

# Keep Android formatting, paths, escaped characters, literals and brand names intact.
protected = re.compile(
    r'%[0-9]+\$[-+ 0#,(]*\d*(?:\.\d+)?[a-zA-Z]|%[-+ 0#,(]*\d*(?:\.\d+)?[a-zA-Z%]'
    r'|\\(?:u[0-9a-fA-F]{4}|.)|https?://[^\s]+|@[a-z]+/[^\s]+'
    r'|\b(?:Essentials|Tasker|Shizuku|Dhizuku|AirSync|Android|Spotify|GitHub|Pixel|Quick Share|Bluetooth|Wi-Fi|ADB|USB|NFC|VPN|DNS|OTP|JSON|OLED|Starlink)\b'
)
memo = {}
def text_slots(element):
    yield element, "text"
    for child in element:
        if isinstance(child.tag, str):
            yield from text_slots(child)
        yield child, "tail"

def normalized(value):
    return re.sub(r"\s+", " ", value or "").strip()

def queue(source_node, target_node):
    for (en, ea), (pl, pa) in zip(text_slots(source_node), text_slots(target_node), strict=True):
        original = getattr(en, ea)
        translated = getattr(pl, pa)
        if original and any(c.isalpha() for c in protected.sub("", original)) and normalized(original) != normalized(translated):
            memo.setdefault(original, translated)
    return

for key in existing.keys() & source.keys():
    if len(list(text_slots(existing[key]))) == len(list(text_slots(source[key]))):
        queue(source[key], existing[key])

todo = []
for key, original in source.items():
    candidate = existing.get(key)
    if candidate is None:
        candidate = copy.deepcopy(original)
        polish.getroot().append(candidate)
    if len(list(text_slots(candidate))) != len(list(text_slots(original))):
        continue
    for (en, ea), (pl, pa) in zip(text_slots(original), text_slots(candidate), strict=True):
        value = getattr(en, ea)
        if value and normalized(value) == normalized(getattr(pl, pa)) and any(c.isalpha() for c in protected.sub("", value)):
            todo.append((pl, pa, value))

def tokenize(value):
    literal = {}
    def mask(match):
        marker = f"ZXQ{len(literal)}QXZ"
        literal[marker] = match[0]
        return marker
    return protected.sub(mask, value).strip(), literal

pending = {}
for _, _, value in todo:
    if value not in memo and value not in pending:
        pending[value] = tokenize(value)

def safe_android(value):
    return re.sub(r'(?<!\\)[\'"]', lambda m: chr(92) + m[0], value)

def run_batch(values):
    tokens = [encode(v) for v in values]
    result = translator.translate_batch(tokens, beam_size=3, max_input_length=1024, max_decoding_length=1024, batch_type="tokens", max_batch_size=512)
    return [decode(r.hypotheses[0]) for r in result]

failures = []
items = list(pending.items())
for start in range(0, len(items), 128):
    batch = items[start:start + 128]
    translated = run_batch([masked for _, (masked, _) in batch])
    for (value, (_, literal)), rendered in zip(batch, translated, strict=True):
        rendered = re.sub(r"Z\s*X\s*Q\s*(\d+)\s*Q\s*X\s*Z", lambda m: f"ZXQ{m[1]}QXZ", rendered, flags=re.I)
        if any(rendered.count(marker) != 1 for marker in literal):
            failures.append(value)
            continue
        for marker, original in literal.items():
            rendered = rendered.replace(marker, original)
        if rendered.strip():
            memo[value] = safe_android(rendered)
    print(f"{start + len(batch)}/{len(items)}", flush=True)

fragments = {}
for value in failures:
    fragments[value] = re.split(f"({protected.pattern})", value)
pieces = list(dict.fromkeys(piece.strip() for parts in fragments.values() for piece in parts[::2] if any(c.isalpha() for c in piece)))
converted = {}
for start in range(0, len(pieces), 128):
    batch = pieces[start:start + 128]
    converted.update(zip(batch, run_batch(batch), strict=True))
for value, parts in fragments.items():
    for index in range(0, len(parts), 2):
        part = parts[index]
        if part.strip() in converted:
            parts[index] = part[:len(part)-len(part.lstrip())] + converted[part.strip()] + part[len(part.rstrip()):]
    memo[value] = safe_android("".join(parts))

for node, attr, english in todo:
    if english in memo:
        setattr(node, attr, memo[english])
etree.indent(polish, space="    ")
polish.write(str(polish_path), encoding="utf-8", xml_declaration=True, pretty_print=True)
print(f"Filled {len(todo)} text slots with {len(failures)} fallback cases", flush=True)
