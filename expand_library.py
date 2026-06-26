# -*- coding: utf-8 -*-
"""话术库批量扩充 v2 — 快速版"""
import json, gzip, time, requests, sys, os

API_KEY = '你的DeepSeek_API_Key'  # 替换成你的 Key
API_URL = 'https://api.deepseek.com/v1/chat/completions'
INPUT = 'app/src/main/assets/reply_library.json.gz'
OUTPUT = 'app/src/main/assets/reply_library.json.gz'

TARGET = 100  # 每条种子扩到100条
MAX_RETRY = 3

with gzip.open(INPUT, 'rt', encoding='utf-8') as f:
    library = json.load(f)

total_seeds = sum(len(v) for v in library.values())
print(f'Seeds: {total_seeds} | Target/seed: {TARGET} | Max total: {total_seeds * TARGET}')
print('=' * 50)

expanded = {}
done = 0
start_time = time.time()

for cat, seeds in library.items():
    expanded[cat] = []
    for seed in seeds:
        variants = [seed]
        retries = 0
        while len(variants) < TARGET and retries < MAX_RETRY:
            count = min(25, TARGET - len(variants))
            try:
                resp = requests.post(API_URL, headers={
                    'Authorization': f'Bearer {API_KEY}',
                    'Content-Type': 'application/json'
                }, json={
                    'model': 'deepseek-chat',
                    'messages': [{
                        'role': 'system',
                        'content': '输出纯文本，每行一条话术。不要编号、引号、解释。'
                    }, {
                        'role': 'user',
                        'content': f'改写这句话生成{count}种不同说法，换句式语气词词序，保持原意15-40字：{seed}'
                    }],
                    'max_tokens': 2500,
                    'temperature': 0.95
                }, timeout=30)
                data = resp.json()
                if 'choices' in data:
                    for line in data['choices'][0]['message']['content'].split('\n'):
                        line = line.strip()
                        if 8 < len(line) < 80 and line not in variants:
                            variants.append(line)
                retries += 1
                time.sleep(0.2)
            except:
                time.sleep(2)
                retries += 1

        expanded[cat].extend(variants)
        done += 1
        total_now = sum(len(v) for v in expanded.values())
        elapsed = time.time() - start_time
        eta = elapsed / done * (total_seeds - done) if done > 0 else 0
        pct = done * 100 // total_seeds
        bar = '#' * (pct // 4) + '-' * (25 - pct // 4)
        print(f'\r[{bar}] {pct}% {done}/{total_seeds} | {total_now} entries | ETA {eta:.0f}s', end='')
        sys.stdout.flush()

print('\nSaving...')
json_str = json.dumps(expanded, ensure_ascii=False, separators=(',', ':'))
with gzip.open(OUTPUT, 'wt', encoding='utf-8', compresslevel=9) as f:
    f.write(json_str)

total = sum(len(v) for v in expanded.values())
size_kb = os.path.getsize(OUTPUT) / 1024
elapsed = time.time() - start_time
print(f'DONE! {total} entries | {size_kb:.1f} KB | {elapsed:.0f}s')
