from pathlib import Path
import re

root = Path(".")
root_html = root / "index.html"
asset_html = root / "app/src/main/assets/index.html"
html = root_html.read_text(encoding="utf-8")

m = re.search(r'(<script\b[^>]*>)([\s\S]*?)(</script>)', html, flags=re.IGNORECASE)
assert m, "Тег <script> не найден"
prefix, code, suffix = m.group(1), m.group(2), m.group(3)

# 1. Склеиваем разорванные регулярки с переносом строки внутри /.../ (заменяя перевод строки на \n в регулярке)
fixed_regex = 0
def join_rx(mt):
    global fixed_regex
    body = mt.group(2)
    if "\n" in body or "\r" in body:
        fixed_regex += 1
        clean_body = re.sub(r'\r?\n\s*', r'\\n', body)
        return f"{mt.group(1)}/{clean_body}/{mt.group(3)}"
    return mt.group(0)

rx_pat = re.compile(
    r'(\(|,|=|:|\breturn\b)(\s*)/(?!/)((?:\\.|[^/\\\n\r]){0,120}(?:\r?\n(?:\\.|[^/\\\n\r]){0,120})+)/([gimsuy]*)',
    flags=re.MULTILINE
)
code = rx_pat.sub(join_rx, code)

# 2. Разворачиваем оставшиеся literal \n вне строковых литералов
expanded_nl = 0
out_lines = []
for line in code.splitlines():
    if "\\n" in line:
        parts = re.split(r'(\\n)', line)
        buf = []
        sq = dq = tpl = esc = False
        for seg in parts:
            if seg == "\\n" and not sq and not dq and not tpl:
                buf.append("\n")
                expanded_nl += 1
            else:
                for ch in seg:
                    if esc:
                        esc = False
                        continue
                    if ch == "\\":
                        esc = True
                        continue
                    if ch == "'" and not dq and not tpl:
                        sq = not sq
                    elif ch == '"' and not sq and not tpl:
                        dq = not dq
                    elif ch == "`" and not sq and not dq:
                        tpl = not tpl
                buf.append(seg)
        out_lines.append("".join(buf))
    else:
        out_lines.append(line)

new_code = "\n".join(out_lines)
new_html = html[:m.start()] + prefix + new_code + suffix + html[m.end():]

root_html.write_text(new_html, encoding="utf-8")
if asset_html.parent.exists():
    asset_html.write_text(new_html, encoding="utf-8")

print(f"Склеено регулярок: {fixed_regex} | Развёрнуто \\n: {expanded_nl}")
print("Синхронизировано с assets/index.html:",
      not asset_html.exists() or new_html == asset_html.read_text(encoding="utf-8"))
