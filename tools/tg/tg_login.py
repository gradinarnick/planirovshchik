"""Одноразовый вход в Telegram. Два шага:
  python3 tg_login.py send  <api_id> <api_hash> <телефон>   -> Telegram присылает код
  python3 tg_login.py check <api_id> <api_hash> <телефон> <код> [пароль_2FA]  -> печатает строку сессии
"""
import sys, asyncio, json, os
from telethon import TelegramClient
from telethon.sessions import StringSession
from telethon.errors import SessionPasswordNeededError

STATE = os.path.expanduser('~/.tg_login_state.json')

async def main():
    mode, api_id, api_hash, phone = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4]
    if mode == 'send':
        c = TelegramClient(StringSession(), api_id, api_hash)
        await c.connect()
        r = await c.send_code_request(phone)
        json.dump({'session': c.session.save(), 'hash': r.phone_code_hash}, open(STATE, 'w'))
        print('Код отправлен в Telegram')
        await c.disconnect()
    else:
        st = json.load(open(STATE))
        c = TelegramClient(StringSession(st['session']), api_id, api_hash)
        await c.connect()
        try:
            await c.sign_in(phone, sys.argv[5], phone_code_hash=st['hash'])
        except SessionPasswordNeededError:
            if len(sys.argv) < 7:
                print('NEED_2FA'); return
            await c.sign_in(password=sys.argv[6])
        me = await c.get_me()
        print('Вошли как', me.first_name)
        open(os.path.expanduser('~/.tg_session.txt'), 'w').write(c.session.save())
        os.remove(STATE)
        await c.disconnect()

asyncio.run(main())
