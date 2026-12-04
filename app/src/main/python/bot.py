# -*- coding: utf-8 -*-
"""سلف‌بات سروش: داخل برنامه‌ی اندروید با Chaquopy اجرا می‌شه"""
import asyncio, os, threading, time, traceback

from nsplusthon import SoroushClient, events
from nsplusthon.sessions import StringSession

_loop = asyncio.new_event_loop()
threading.Thread(target=_loop.run_forever, daemon=True).start()

_client = None
_cfg = {"target": 0, "reply": "", "on": False}
_gate = {"reply": 0.0}
_handler_on = False
_watch_on = False


def _run(coro, timeout=90):
    return asyncio.run_coroutine_threadsafe(coro, _loop).result(timeout)


def _bridge():
    from java import jclass
    return jclass("com.parsa.splusalert.Bridge")


def _log(msg):
    try:
        _bridge().log(str(msg))
    except Exception:
        print(msg)


def _path(files):
    return os.path.join(files, "session.txt")


# ---------------- ورود به حساب ----------------
def begin_login(files, phone):
    async def go():
        global _client
        if _client is not None:
            try:
                await _client.disconnect()
            except Exception:
                pass
        _client = SoroushClient(StringSession(""))
        await _client.connect()
        await _client.send_code_request(phone)
    _run(go())
    return True


def finish_login(files, phone, code, password):
    async def go():
        try:
            await _client.sign_in(phone, code)
        except Exception as e:
            if "password" in type(e).__name__.lower() and password:
                await _client.sign_in(password=password)
            else:
                raise
        with open(_path(files), "w") as f:
            f.write(_client.session.save())
    _run(go())
    return True


def logout(files):
    global _client, _handler_on
    _cfg["on"] = False

    async def go():
        global _client, _handler_on
        if _client is not None:
            try:
                await _client.disconnect()
            except Exception:
                pass
        _client = None
        _handler_on = False
    _run(go())
    try:
        os.remove(_path(files))
    except Exception:
        pass
    return True


# ---------------- زیر نظر گرفتن پیام‌ها ----------------
async def _on_msg(event):
    try:
        if not _cfg["on"] or event.sender_id != _cfg["target"]:
            return
        now = time.time()
        if _cfg["reply"] and now - _gate["reply"] >= 30:      # ۱) جواب فوری
            _gate["reply"] = now
            await event.reply(_cfg["reply"])
        _bridge().onMessage(event.raw_text or "")              # ۲) اعلان + ویبره + باز شدن چت
    except Exception:
        _log("خطا در پردازش پیام: " + traceback.format_exc()[-300:])


async def _watchdog():
    while True:
        await asyncio.sleep(45)
        try:
            if _client is not None and _cfg["on"] and not _client.is_connected():
                await _client.connect()
                _log("اتصال دوباره برقرار شد")
        except Exception as e:
            _log("watchdog: " + str(e))


def start_watch(files, target, reply):
    global _watch_on
    _cfg.update(target=int(target), reply=reply)

    async def go():
        global _client, _handler_on
        if _client is None:
            with open(_path(files)) as f:
                _client = SoroushClient(StringSession(f.read().strip()))
        if not _client.is_connected():
            await _client.connect()
        if not await _client.is_user_authorized():
            raise RuntimeError("اول باید وارد حساب بشی")
        if not _handler_on:
            _client.add_event_handler(_on_msg, events.NewMessage(incoming=True))
            _handler_on = True
    _run(go())
    _cfg["on"] = True
    if not _watch_on:
        _watch_on = True
        asyncio.run_coroutine_threadsafe(_watchdog(), _loop)
    return True


def stop_watch():
    _cfg["on"] = False
    return True
