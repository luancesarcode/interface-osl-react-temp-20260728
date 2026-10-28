"""Proteção local de segredos (token da API RAD).

No Windows usa DPAPI do usuário atual: o valor gravado no SQLite só pode ser
decifrado pela mesma conta do Windows. Em outros sistemas (apenas desenvolvimento)
o valor é guardado codificado, sem cifragem.
"""
from __future__ import annotations

import base64
import sys

_DPAPI_PREFIX = "dpapi:"
_PLAIN_PREFIX = "plain:"


if sys.platform == "win32":
    import ctypes
    from ctypes import wintypes

    class _DataBlob(ctypes.Structure):
        _fields_ = [("cbData", wintypes.DWORD), ("pbData", ctypes.POINTER(ctypes.c_char))]

    _crypt32 = ctypes.windll.crypt32
    _kernel32 = ctypes.windll.kernel32
    _CRYPTPROTECT_UI_FORBIDDEN = 0x01
    _ENTROPY = b"OSLMeter3001A/rad-token/v1"

    def _blob(data: bytes) -> tuple[_DataBlob, ctypes.Array]:
        buffer = ctypes.create_string_buffer(data, len(data))
        return _DataBlob(len(data), ctypes.cast(buffer, ctypes.POINTER(ctypes.c_char))), buffer

    def _take(blob: _DataBlob) -> bytes:
        try:
            return ctypes.string_at(blob.pbData, blob.cbData)
        finally:
            _kernel32.LocalFree(ctypes.cast(blob.pbData, ctypes.c_void_p))

    def _protect(data: bytes) -> bytes:
        source, _keep = _blob(data)
        entropy, _keep_entropy = _blob(_ENTROPY)
        target = _DataBlob()
        if not _crypt32.CryptProtectData(
            ctypes.byref(source), ctypes.c_wchar_p("OSLMeter"), ctypes.byref(entropy),
            None, None, _CRYPTPROTECT_UI_FORBIDDEN, ctypes.byref(target),
        ):
            raise OSError("Não foi possível proteger o segredo com DPAPI.")
        return _take(target)

    def _unprotect(data: bytes) -> bytes:
        source, _keep = _blob(data)
        entropy, _keep_entropy = _blob(_ENTROPY)
        target = _DataBlob()
        if not _crypt32.CryptUnprotectData(
            ctypes.byref(source), None, ctypes.byref(entropy),
            None, None, _CRYPTPROTECT_UI_FORBIDDEN, ctypes.byref(target),
        ):
            raise OSError("Não foi possível ler o segredo protegido com DPAPI.")
        return _take(target)


def protect(value: str) -> str:
    if sys.platform == "win32":
        return _DPAPI_PREFIX + base64.b64encode(_protect(value.encode("utf-8"))).decode("ascii")
    return _PLAIN_PREFIX + base64.b64encode(value.encode("utf-8")).decode("ascii")


def unprotect(stored: str) -> str:
    if stored.startswith(_DPAPI_PREFIX):
        if sys.platform != "win32":
            raise OSError("Segredo protegido por DPAPI só pode ser lido no Windows.")
        return _unprotect(base64.b64decode(stored[len(_DPAPI_PREFIX):])).decode("utf-8")
    if stored.startswith(_PLAIN_PREFIX):
        return base64.b64decode(stored[len(_PLAIN_PREFIX):]).decode("utf-8")
    raise ValueError("Formato de segredo desconhecido.")
