// ==WindhawkMod==
// @id              taskbar-w11-centre
// @name            Barre des tâches façon Windows 11 (Windows 10)
// @description     Centre les icônes de la barre des tâches de Windows 10 comme sous Windows 11, sur tous les écrans
// @version         1.0
// @author          Antoine
// @include         explorer.exe
// @architecture    x86-64
// @compilerOptions -lole32 -loleaut32 -luuid
// ==/WindhawkMod==

// ==WindhawkModReadme==
/*
# Barre des tâches façon Windows 11 (Windows 10)

Centre le groupe d'icônes (épinglées + ouvertes) de la barre des tâches,
sur l'écran principal et les écrans secondaires. Le bouton Démarrer d'origine
est masqué (LiteStart le remplace) ou suit le groupe, comme sous Windows 11.
Remplace TaskbarX.

Fonctionne en mémoire uniquement, dans explorer.exe : désactiver le mod
remet la barre des tâches d'origine.
*/
// ==/WindhawkModReadme==

// ==WindhawkModSettings==
/*
- masquerStart: true
  $name: Masquer le bouton Démarrer d'origine
  $description: À garder si LiteStart (épingle « Démarrer ») remplace le menu Démarrer
- startAvecIcones: true
  $name: Bouton Démarrer collé aux icônes
  $description: Place le bouton Démarrer juste à gauche du groupe centré, comme Windows 11
- intervalle: 400
  $name: Intervalle de recalcul (ms)
  $description: Fréquence de vérification de la position (200 à 2000)
*/
// ==/WindhawkModSettings==

#include <windows.h>
#include <uiautomation.h>
#include <algorithm>
#include <atomic>
#include <vector>

static std::atomic<bool> g_stop{false};
static HANDLE g_thread = nullptr;
static std::atomic<bool> g_startAvecIcones{true};
static std::atomic<int> g_intervalle{400};
static std::atomic<bool> g_masquerStart{true};

static void LireReglages() {
    g_masquerStart = Wh_GetIntSetting(L"masquerStart") != 0;
    g_startAvecIcones = Wh_GetIntSetting(L"startAvecIcones") != 0;
    int v = Wh_GetIntSetting(L"intervalle");
    if (v < 200) v = 200;
    if (v > 2000) v = 2000;
    g_intervalle = v;
}

struct Barre {
    HWND tray;      // Shell_TrayWnd ou Shell_SecondaryTrayWnd
    HWND liste;     // MSTaskListWClass
    HWND start;     // bouton Démarrer (Start) ou nullptr
};

static BOOL CALLBACK EnumBarres(HWND h, LPARAM lp) {
    DWORD pid = 0;
    GetWindowThreadProcessId(h, &pid);
    if (pid != GetCurrentProcessId()) return TRUE;
    wchar_t cls[64];
    if (!GetClassNameW(h, cls, 64)) return TRUE;
    Barre b{h, nullptr, nullptr};
    if (!wcscmp(cls, L"Shell_TrayWnd")) {
        HWND rebar = FindWindowExW(h, nullptr, L"ReBarWindow32", nullptr);
        HWND sw = rebar ? FindWindowExW(rebar, nullptr, L"MSTaskSwWClass", nullptr) : nullptr;
        b.liste = sw ? FindWindowExW(sw, nullptr, L"MSTaskListWClass", nullptr) : nullptr;
        b.start = FindWindowExW(h, nullptr, L"Start", nullptr);
    } else if (!wcscmp(cls, L"Shell_SecondaryTrayWnd")) {
        HWND worker = FindWindowExW(h, nullptr, L"WorkerW", nullptr);
        b.liste = worker ? FindWindowExW(worker, nullptr, L"MSTaskListWClass", nullptr) : nullptr;
        b.start = FindWindowExW(h, nullptr, L"Start", nullptr);
    } else {
        return TRUE;
    }
    if (b.liste) reinterpret_cast<std::vector<Barre>*>(lp)->push_back(b);
    return TRUE;
}

// Largeur occupée par les boutons de la liste (UI Automation, appelé hors du fil d'interface).
static int LargeurBoutons(IUIAutomation* uia, HWND liste, bool vertical) {
    IUIAutomationElement* el = nullptr;
    if (FAILED(uia->ElementFromHandle(liste, &el)) || !el) return -1;
    IUIAutomationCondition* vrai = nullptr;
    uia->CreateTrueCondition(&vrai);
    IUIAutomationElementArray* enfants = nullptr;
    int total = -1;
    if (vrai && SUCCEEDED(el->FindAll(TreeScope_Children, vrai, &enfants)) && enfants) {
        int n = 0;
        enfants->get_Length(&n);
        LONG mini = LONG_MAX, maxi = LONG_MIN;
        for (int i = 0; i < n; i++) {
            IUIAutomationElement* e = nullptr;
            if (FAILED(enfants->GetElement(i, &e)) || !e) continue;
            RECT r{};
            if (SUCCEEDED(e->get_CurrentBoundingRectangle(&r)) && r.right > r.left) {
                mini = std::min<LONG>(mini, vertical ? r.top : r.left);
                maxi = std::max<LONG>(maxi, vertical ? r.bottom : r.right);
            }
            e->Release();
        }
        total = (maxi > mini) ? int(maxi - mini) : 0;
        enfants->Release();
    }
    if (vrai) vrai->Release();
    el->Release();
    return total;
}

static void Centrer(IUIAutomation* uia, const Barre& b) {
    RECT rt, rl;
    if (!GetWindowRect(b.tray, &rt) || !GetWindowRect(b.liste, &rl)) return;
    bool vertical = (rt.bottom - rt.top) > (rt.right - rt.left);
    if (vertical) return;  // barre verticale : on laisse Windows faire
    HWND parent = GetParent(b.liste);
    RECT rp;
    if (!parent || !GetWindowRect(parent, &rp)) return;

    int largeur = LargeurBoutons(uia, b.liste, false);
    if (largeur <= 0) return;

    if (b.start && g_masquerStart) {
        if (IsWindowVisible(b.start)) ShowWindow(b.start, SW_HIDE);
    } else if (b.start && !IsWindowVisible(b.start)) {
        ShowWindow(b.start, SW_SHOW);
    }
    HWND start = g_masquerStart ? nullptr : b.start;
    int startL = 0;
    RECT rs{};
    if (start && GetWindowRect(start, &rs)) startL = rs.right - rs.left;
    bool startSuit = g_startAvecIcones && start;
    int groupe = largeur + (startSuit ? startL : 0);

    // Position voulue (coordonnées écran) du début du groupe, centrée sur la barre.
    int debut = rt.left + ((rt.right - rt.left) - groupe) / 2;
    int xListeEcran = debut + (startSuit ? startL : 0);
    // Jamais avant le début de la zone réservée aux boutons, ni au-delà de sa fin.
    int minX = rp.left;
    int maxX = rp.right - largeur;
    if (xListeEcran < minX) xListeEcran = minX;
    if (maxX >= minX && xListeEcran > maxX) xListeEcran = maxX;

    int xRel = xListeEcran - rp.left;
    int largeurListe = rp.right - xListeEcran;
    if (largeurListe < largeur) largeurListe = largeur;
    POINT actuel{rl.left, rl.top};
    ScreenToClient(parent, &actuel);
    if (abs(actuel.x - xRel) > 1 || (rl.right - rl.left) != largeurListe) {
        SetWindowPos(b.liste, nullptr, xRel, actuel.y, largeurListe, rl.bottom - rl.top,
                     SWP_NOZORDER | SWP_NOACTIVATE | SWP_ASYNCWINDOWPOS);
    }

    if (start) {
        POINT ps{rs.left, rs.top};
        ScreenToClient(b.tray, &ps);
        int voulu = startSuit ? (xListeEcran - startL - rt.left) : 0;
        if (voulu < 0) voulu = 0;
        if (abs(ps.x - voulu) > 1)
            SetWindowPos(b.start, nullptr, voulu, ps.y, 0, 0,
                         SWP_NOZORDER | SWP_NOACTIVATE | SWP_NOSIZE | SWP_ASYNCWINDOWPOS);
    }
}

static void Remettre() {
    std::vector<Barre> barres;
    EnumWindows(EnumBarres, (LPARAM)&barres);
    for (auto& b : barres) {
        HWND parent = GetParent(b.liste);
        RECT rp, rl;
        if (parent && GetWindowRect(parent, &rp) && GetWindowRect(b.liste, &rl)) {
            POINT p{rl.left, rl.top};
            ScreenToClient(parent, &p);
            SetWindowPos(b.liste, nullptr, 0, p.y, rp.right - rp.left, rl.bottom - rl.top,
                         SWP_NOZORDER | SWP_NOACTIVATE | SWP_ASYNCWINDOWPOS);
        }
        if (b.start) {
            ShowWindow(b.start, SW_SHOW);
            RECT rs;
            if (GetWindowRect(b.start, &rs)) {
                POINT p{rs.left, rs.top};
                ScreenToClient(b.tray, &p);
                SetWindowPos(b.start, nullptr, 0, p.y, 0, 0,
                             SWP_NOZORDER | SWP_NOACTIVATE | SWP_NOSIZE | SWP_ASYNCWINDOWPOS);
            }
        }
    }
}

static DWORD WINAPI Boucle(LPVOID) {
    CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    IUIAutomation* uia = nullptr;
    CoCreateInstance(CLSID_CUIAutomation, nullptr, CLSCTX_INPROC_SERVER, IID_IUIAutomation, (void**)&uia);
    if (!uia) {
        Wh_Log(L"UI Automation indisponible");
        CoUninitialize();
        return 0;
    }
    while (!g_stop) {
        std::vector<Barre> barres;
        EnumWindows(EnumBarres, (LPARAM)&barres);
        for (auto& b : barres) Centrer(uia, b);
        for (int t = 0; t < g_intervalle && !g_stop; t += 50) Sleep(50);
    }
    uia->Release();
    CoUninitialize();
    return 0;
}

BOOL Wh_ModInit() {
    LireReglages();
    g_stop = false;
    g_thread = CreateThread(nullptr, 0, Boucle, nullptr, 0, nullptr);
    return g_thread != nullptr;
}

void Wh_ModUninit() {
    g_stop = true;
    if (g_thread) {
        WaitForSingleObject(g_thread, 5000);
        CloseHandle(g_thread);
        g_thread = nullptr;
    }
    Remettre();
}

void Wh_ModSettingsChanged() {
    LireReglages();
}
