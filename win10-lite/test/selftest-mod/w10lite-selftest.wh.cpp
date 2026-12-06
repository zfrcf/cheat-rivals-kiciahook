// ==WindhawkMod==
// @id              w10lite-selftest
// @name            Win10 Lite - auto-test Windhawk
// @description     Mod de test : prouve que le moteur Windhawk se charge dans explorer.exe et que le hooking fonctionne.
// @version         1.0
// @include         explorer.exe
// ==/WindhawkMod==

// Utilisé uniquement par la VM de test (jamais livré dans l'ISO).
#include <windows.h>

using Beep_t = BOOL(WINAPI*)(DWORD, DWORD);
static Beep_t Beep_Original;
static volatile LONG g_hit = 0;

static BOOL WINAPI Beep_Hook(DWORD freq, DWORD dur) {
    if (freq == 4242 && dur == 1) {  // appel sentinelle émis par le mod lui-même
        InterlockedExchange(&g_hit, 1);
        return TRUE;
    }
    return Beep_Original(freq, dur);
}

static void Mark(const char* s) {
    HANDLE h = CreateFileW(L"C:\\Windows\\Temp\\w10lite-windhawk-mod-ok.txt", FILE_APPEND_DATA,
                           FILE_SHARE_READ | FILE_SHARE_WRITE, nullptr, OPEN_ALWAYS, 0, nullptr);
    if (h != INVALID_HANDLE_VALUE) {
        DWORD w;
        WriteFile(h, s, lstrlenA(s), &w, nullptr);
        CloseHandle(h);
    }
}

BOOL Wh_ModInit() {
    char b[64];
    wsprintfA(b, "init pid=%lu\r\n", GetCurrentProcessId());
    Mark(b);
    void* target = (void*)GetProcAddress(GetModuleHandleW(L"kernel32.dll"), "Beep");
    Wh_SetFunctionHook(target, (void*)Beep_Hook, (void**)&Beep_Original);
    return TRUE;
}

void Wh_ModAfterInit() {
    Beep(4242, 1);
    Mark(g_hit ? "hook=OK\r\n" : "hook=ECHEC\r\n");
}

void Wh_ModUninit() {}
