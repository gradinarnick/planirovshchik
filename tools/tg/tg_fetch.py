"""Читает новые входящие сообщения Telegram (только чтение) и отправляет в Worker /ingest."""
import os, asyncio, json, time, urllib.request
from datetime import datetime, timezone, timedelta
from telethon import TelegramClient
from telethon.sessions import StringSession

if not os.environ.get('TG_SESSION'):
    print('нет TG_SESSION, пропуск'); raise SystemExit(0)
API_ID = int(os.environ['TG_API_ID']); API_HASH = os.environ['TG_API_HASH']
SESSION = os.environ['TG_SESSION']; TOKEN = os.environ['MSG_TOKEN']
WORKER = 'https://gradinarity-msg.gradinarnick.workers.dev/ingest'
WINDOW = timedelta(minutes=int(os.environ.get('WINDOW_MIN', '25')))

def post(items):
    for i in range(0, len(items), 150):
        req = urllib.request.Request(WORKER, json.dumps({'items': items[i:i+150]}).encode(),
            {'content-type': 'application/json', 'authorization': 'Bearer ' + TOKEN})
        print(urllib.request.urlopen(req, timeout=30).read().decode())

async def main():
    since = datetime.now(timezone.utc) - WINDOW
    items = []
    async with TelegramClient(StringSession(SESSION), API_ID, API_HASH) as c:
        async for d in c.iter_dialogs(limit=60):
            if d.date < since: break
            if d.is_channel and not d.is_group: continue
            async for m in c.iter_messages(d.entity, limit=30):
                if m.date < since: break
                if m.out or not (m.message or m.media): continue
                try: s = await m.get_sender(); sender = (getattr(s, 'first_name', None) or getattr(s, 'title', '') or '').strip()
                except Exception: sender = ''
                text = m.message or '[вложение]'
                items.append({'app': 'telegram', 'chat': d.name or sender, 'sender': sender, 'text': text,
                              'ts': int(m.date.timestamp() * 1000), 'key': f'telegram|{d.id}|{m.id}'})
    print('новых кандидатов:', len(items))
    if items: post(items)

asyncio.run(main())
