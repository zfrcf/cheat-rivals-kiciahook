// LiteStart — menu Démarrer façon Windows 11 pour Windows 10 (Win10 Lite FR)
//
// Programme natif léger (Direct2D + DirectWrite, sans .NET) : recherche en haut, grille « Épinglé »,
// « Toutes les applications », « Recommandé » (fichiers récents), compte et alimentation en bas.
// La touche Windows seule et Ctrl+Échap ouvrent ce menu à la place de celui de Windows 10
// (le menu d'origine reste disponible si LiteStart est arrêté).
//
//   LiteStart.exe            démarre en arrière-plan (lancé à l'ouverture de session)
//   LiteStart.exe -autorun   idem, mais ne fait rien si LiteStart tourne déjà
//   LiteStart.exe -toggle    ouvre / ferme le menu (bouton Démarrer épinglé au centre de la barre)
//   LiteStart.exe -show | -hide | -quit
//
// Lancé en administrateur (tâche planifiée à l'ouverture de session), le crochet clavier voit aussi la
// touche Windows quand une fenêtre administrateur a le focus ; les applications sont alors ouvertes
// via l'Explorateur, donc SANS droits administrateur (comme depuis le vrai menu Démarrer).
//
// Données : %APPDATA%\LiteStart\epingles.txt (une application épinglée par ligne).

#ifndef UNICODE
#define UNICODE
#endif
#ifndef _UNICODE
#define _UNICODE
#endif
#define _WIN32_WINNT 0x0A00
#define WINVER 0x0A00
#define WIN32_LEAN_AND_MEAN
#define NOMINMAX
#define SECURITY_WIN32
#include <windows.h>
#include <windowsx.h>
#include <shellapi.h>
#include <shlobj.h>
#include <shobjidl.h>
#include <shlwapi.h>
#include <d2d1.h>
#include <dwrite.h>
#include <wincodec.h>
#include <powrprof.h>
#include <sddl.h>
#include <security.h>
#include <shellscalingapi.h>
#include <exdisp.h>
#include <tlhelp32.h>
#include <uxtheme.h>
#include <shldisp.h>
#include <string>
#include <vector>
#include <algorithm>
#include <cmath>
#include <cstdio>

// ------------------------------------------------------------------------------------------------
// Constantes
// ------------------------------------------------------------------------------------------------
static const wchar_t* kClass = L"LiteStartMenu";
static const ULONG_PTR kMarker = 0x4C535452;   // marque nos propres frappes simulées
enum { WM_APP_TOGGLE = WM_APP + 1, WM_APP_SHOW, WM_APP_HIDE, WM_APP_REFRESH, WM_APP_RETAKE };
enum { TIMER_ANIM = 1, TIMER_PRELOAD = 2, TIMER_WATCH = 3, TIMER_REFRESH = 4, TIMER_TITLE = 5, TIMER_SHELL = 6 };

// Dimensions en pixels logiques (96 ppp), proches du menu Démarrer de Windows 11
static const float MW = 642, MH = 726;   // menu
static const float SH = 28;              // marge réservée à l'ombre
static const float RAD = 8;              // rayon des coins
static const float GAP = 12;             // espace au-dessus de la barre des tâches
static const int   COLS = 6, ROWS = 3;   // grille « Épinglé »
static const float TW = 96, TH = 84;     // tuile
static const float GX = (MW - COLS * TW) / 2, GY = 124;
static const float BOT = MH - 64;        // haut de la barre du bas
static const float LIST_T = 124, LIST_B = BOT - 8;

static D2D1_COLOR_F Rgb(unsigned rgb, float a = 1.f) {
    return D2D1::ColorF(((rgb >> 16) & 255) / 255.f, ((rgb >> 8) & 255) / 255.f, (rgb & 255) / 255.f, a);
}
static D2D1_COLOR_F White(float a) { return D2D1::ColorF(1, 1, 1, a); }
static const unsigned C_BG = 0x242424, C_BOTTOM = 0x1C1C1C, C_SEARCH = 0x1B1B1B, C_ACCENT = 0x60CDFF;

// ------------------------------------------------------------------------------------------------
// Données
// ------------------------------------------------------------------------------------------------
struct App {
    std::wstring id, name, fold, idFold;
    wchar_t letter = L'#';
    IShellItem* item = nullptr;
    ID2D1Bitmap* icon = nullptr;
    bool iconTried = false;
};
struct Recent {
    std::wstring lnk, name, sub;
    IShellItem* item = nullptr;
    ID2D1Bitmap* icon = nullptr;
    bool iconTried = false;
};
struct Setting { const wchar_t* name; const wchar_t* keys; const wchar_t* uri; };
static const Setting kSettings[] = {
    {L"Affichage", L"ecran resolution luminosite display moniteur plusieurs ecrans", L"ms-settings:display"},
    {L"Son", L"audio volume haut-parleur micro sound", L"ms-settings:sound"},
    {L"Wi-Fi", L"wifi sans fil reseau internet", L"ms-settings:network-wifi"},
    {L"Réseau et Internet", L"network ethernet internet vpn proxy", L"ms-settings:network"},
    {L"Bluetooth et autres appareils", L"bluetooth peripheriques souris casque manette", L"ms-settings:bluetooth"},
    {L"Windows Update", L"mise a jour mises a jour update", L"ms-settings:windowsupdate"},
    {L"Applications et fonctionnalités", L"desinstaller programmes logiciels apps", L"ms-settings:appsfeatures"},
    {L"Applications par défaut", L"navigateur par defaut ouvrir avec", L"ms-settings:defaultapps"},
    {L"Applications au démarrage", L"demarrage lancement automatique startup", L"ms-settings:startupapps"},
    {L"Comptes", L"compte utilisateur mot de passe connexion", L"ms-settings:yourinfo"},
    {L"Arrière-plan", L"fond d ecran wallpaper image bureau", L"ms-settings:personalization-background"},
    {L"Couleurs", L"theme sombre clair mode couleur accent", L"ms-settings:colors"},
    {L"Barre des tâches", L"taskbar icones notification", L"ms-settings:taskbar"},
    {L"Alimentation et mise en veille", L"veille energie ecran batterie power", L"ms-settings:powersleep"},
    {L"Stockage", L"disque espace nettoyage storage", L"ms-settings:storagesense"},
    {L"Souris", L"pointeur curseur mouse", L"ms-settings:mousetouchpad"},
    {L"Clavier et saisie", L"clavier frappe typing", L"ms-settings:typing"},
    {L"Imprimantes et scanners", L"imprimante scanner printer", L"ms-settings:printers"},
    {L"Date et heure", L"horloge fuseau date heure", L"ms-settings:dateandtime"},
    {L"Langue", L"region langue clavier", L"ms-settings:regionlanguage"},
    {L"Confidentialité", L"vie privee autorisations camera micro localisation", L"ms-settings:privacy"},
    {L"Sécurité Windows", L"antivirus defender pare-feu securite", L"windowsdefender:"},
    {L"Notifications", L"notifications alertes", L"ms-settings:notifications"},
    {L"Mode jeu", L"jeux game gaming", L"ms-settings:gaming-gamemode"},
    {L"Graphiques", L"gpu carte graphique performances", L"ms-settings:display-advancedgraphics"},
};

struct DefaultPin { const wchar_t* id; const wchar_t* name; };
static const DefaultPin kDefaultPins[] = {
    {L"MSEdge", L"Microsoft Edge"},
    {L"Microsoft.Windows.Explorer", L"Explorateur de fichiers"},
    {L"windows.immersivecontrolpanel_cw5n1h2txyewy!microsoft.windows.immersivecontrolpanel", L"Paramètres"},
    {L"Microsoft.WindowsStore_8wekyb3d8bbwe!App", L"Microsoft Store"},
    {L"Microsoft.Windows.Photos_8wekyb3d8bbwe!App", L"Photos"},
    {L"Microsoft.WindowsCalculator_8wekyb3d8bbwe!App", L"Calculatrice"},
    {L"{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\notepad.exe", L"Bloc-notes"},
    {L"{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\mspaint.exe", L"Paint"},
    {L"Microsoft.ScreenSketch_8wekyb3d8bbwe!App", L"Capture d'écran et croquis"},
    {L"Microsoft.MicrosoftStickyNotes_8wekyb3d8bbwe!App", L"Pense-bêtes"},
    {L"Microsoft.ZuneVideo_8wekyb3d8bbwe!Microsoft.ZuneVideo", L"Films et TV"},
    {L"", L"Windhawk"},
    {L"Microsoft.Windows.ControlPanel", L"Panneau de configuration"},
    {L"{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\Taskmgr.exe", L"Gestionnaire des tâches"},
    {L"{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe", L"Windows PowerShell"},
    {L"{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\cmd.exe", L"Invite de commandes"},
};

enum View { V_HOME, V_ALL, V_SEARCH };
enum HitKind { H_NONE, H_ALLBTN, H_BACKBTN, H_MOREBTN, H_PIN, H_REC, H_APPROW, H_RESULT,
               H_USER, H_POWER, H_SETTINGS, H_EXPLORER, H_PAGEDOT, H_SEARCHBOX };
struct Hit { D2D1_RECT_F r; int kind; int idx; };
// Résultat de recherche : type 0 = application, 1 = paramètre, 2 = recherche dans les fichiers
struct Result { int type; int idx; };

// ------------------------------------------------------------------------------------------------
// État global
// ------------------------------------------------------------------------------------------------
static HINSTANCE g_inst;
static HWND g_hwnd;
static HHOOK g_hook;
static ID2D1Factory* g_d2d;
static IDWriteFactory* g_dw;
static IWICImagingFactory* g_wic;
static ID2D1DCRenderTarget* g_rt;
static ID2D1SolidColorBrush* g_br;
static HDC g_memdc;
static HBITMAP g_dib;
static int g_bw, g_bh;          // taille de la surface en pixels
static float g_scale = 1.f;     // ppp / 96
static float g_rtScale = 0.f;   // échelle de la cible de rendu actuelle
static IDWriteTextFormat *tfHeader, *tfLabel, *tfBody, *tfSmall, *tfSearch, *tfBig, *tfBtn, *tfGlyph, *tfGlyphS, *tfLetter;

static std::vector<App> g_apps;
static std::vector<std::wstring> g_pins;   // identifiants AppsFolder
static std::vector<Recent> g_recent;
static std::vector<Result> g_results;
static std::vector<Hit> g_hits;
static std::wstring g_userName;
static ID2D1Bitmap* g_avatar;
static bool g_avatarTried;

static View g_view = V_HOME;
static std::wstring g_query;
static int g_sel = 0, g_page = 0;
static float g_scroll = 0, g_scrollMax = 0;
static int g_hoverKind = H_NONE, g_hoverIdx = -1, g_downKind = H_NONE, g_downIdx = -1;
static bool g_visible, g_inMenu, g_tracking;
static DWORD g_hideTick, g_enumTick, g_animStart, g_startTick;
static int g_winX, g_winY;      // position finale de la fenêtre (pixels)
static HWND g_fgAtShow, g_prevFg;
static bool g_showing;          // activation du menu en cours : désactivations transitoires ignorées
static DWORD g_showTick;        // heure d'ouverture
static int g_retakes;           // premier plan repris depuis l'ouverture
static size_t g_preloadPos;
static bool g_winDown, g_winSent, g_escSwallowed;   // touche Windows enfoncée ; utilisée dans un raccourci

// ------------------------------------------------------------------------------------------------
// Outils
// ------------------------------------------------------------------------------------------------
template <class T> static void SafeRelease(T*& p) { if (p) { p->Release(); p = nullptr; } }

static bool g_debug;   // -debug : journalise aussi chaque ouverture et le premier plan (diagnostic)
static std::wstring LogPath() {
    wchar_t path[MAX_PATH];
    if (!GetTempPathW(MAX_PATH, path)) return L"";
    return std::wstring(path) + L"LiteStart.log";
}
static void Log(const wchar_t* fmt, ...) {
    static int lines = 0;
    if (++lines > 200) return;
    std::wstring path = LogPath();
    if (path.empty()) return;
    wchar_t buf[1024];
    va_list ap; va_start(ap, fmt); _vsnwprintf_s(buf, _countof(buf), _TRUNCATE, fmt, ap); va_end(ap);
    char out[3072];
    int n = WideCharToMultiByte(CP_UTF8, 0, buf, -1, out, sizeof(out) - 2, nullptr, nullptr);
    if (n <= 0) return;
    out[n - 1] = '\n';
    HANDLE f = CreateFileW(path.c_str(), FILE_APPEND_DATA, FILE_SHARE_READ | FILE_SHARE_WRITE, nullptr, OPEN_ALWAYS, 0, nullptr);
    if (f == INVALID_HANDLE_VALUE) return;
    DWORD w; WriteFile(f, out, n, &w, nullptr); CloseHandle(f);
}

// Minuscules sans accents, pour la recherche et le tri par lettre
static std::wstring Fold(const std::wstring& s) {
    std::wstring r; r.reserve(s.size());
    for (wchar_t c : s) {
        wchar_t l = (wchar_t)(ULONG_PTR)CharLowerW((LPWSTR)(ULONG_PTR)c);
        switch (l) {
        case L'à': case L'á': case L'â': case L'ã': case L'ä': case L'å': r += L'a'; break;
        case L'ç': r += L'c'; break;
        case L'è': case L'é': case L'ê': case L'ë': r += L'e'; break;
        case L'ì': case L'í': case L'î': case L'ï': r += L'i'; break;
        case L'ñ': r += L'n'; break;
        case L'ò': case L'ó': case L'ô': case L'õ': case L'ö': r += L'o'; break;
        case L'ù': case L'ú': case L'û': case L'ü': r += L'u'; break;
        case L'ý': case L'ÿ': r += L'y'; break;
        case L'œ': r += L"oe"; break;
        case L'æ': r += L"ae"; break;
        case 0x2019: case 0x2018: r += L'\''; break;
        default: r += l;
        }
    }
    return r;
}

static bool StartsWord(const std::wstring& hay, const std::wstring& q) {
    for (size_t p = hay.find(q); p != std::wstring::npos; p = hay.find(q, p + 1))
        if (p == 0 || !iswalnum(hay[p - 1])) return true;
    return false;
}

static std::wstring AppDataDir() {
    wchar_t p[MAX_PATH];
    if (FAILED(SHGetFolderPathW(nullptr, CSIDL_APPDATA, nullptr, 0, p))) return L"";
    std::wstring d = std::wstring(p) + L"\\LiteStart";
    CreateDirectoryW(d.c_str(), nullptr);
    return d;
}

static float TextWidth(const std::wstring& s, IDWriteTextFormat* f) {
    IDWriteTextLayout* lay = nullptr;
    if (FAILED(g_dw->CreateTextLayout(s.c_str(), (UINT32)s.size(), f, 2000, 100, &lay))) return 0;
    DWRITE_TEXT_METRICS m{}; lay->GetMetrics(&m); lay->Release();
    return m.widthIncludingTrailingWhitespace;
}

// ------------------------------------------------------------------------------------------------
// Icônes
// ------------------------------------------------------------------------------------------------
static ID2D1Bitmap* BitmapFromHBITMAP(HBITMAP hb) {
    DIBSECTION ds{};
    if (!g_rt || GetObjectW(hb, sizeof(ds), &ds) != sizeof(ds) || ds.dsBm.bmBitsPixel != 32 || !ds.dsBm.bmBits) return nullptr;
    int w = ds.dsBm.bmWidth, h = ds.dsBm.bmHeight;
    bool bottomUp = ds.dsBmih.biHeight > 0;
    std::vector<BYTE> px((size_t)w * h * 4);
    for (int y = 0; y < h; y++) {
        const BYTE* src = (const BYTE*)ds.dsBm.bmBits + (size_t)(bottomUp ? h - 1 - y : y) * ds.dsBm.bmWidthBytes;
        memcpy(&px[(size_t)y * w * 4], src, (size_t)w * 4);
    }
    // Alpha absent : opaque. Alpha non prémultiplié (une composante > alpha) : on prémultiplie.
    bool anyAlpha = false, straight = false;
    for (size_t i = 0; i < px.size(); i += 4) {
        BYTE a = px[i + 3];
        if (a) anyAlpha = true;
        if (px[i] > a || px[i + 1] > a || px[i + 2] > a) straight = true;
    }
    for (size_t i = 0; i < px.size(); i += 4) {
        if (!anyAlpha) { px[i + 3] = 255; continue; }
        if (straight) { BYTE a = px[i + 3]; for (int k = 0; k < 3; k++) px[i + k] = (BYTE)(px[i + k] * a / 255); }
    }
    ID2D1Bitmap* bmp = nullptr;
    D2D1_BITMAP_PROPERTIES bp = D2D1::BitmapProperties(D2D1::PixelFormat(DXGI_FORMAT_B8G8R8A8_UNORM, D2D1_ALPHA_MODE_PREMULTIPLIED));
    g_rt->CreateBitmap(D2D1::SizeU(w, h), px.data(), w * 4, bp, &bmp);
    return bmp;
}

static ID2D1Bitmap* IconFromItem(IShellItem* it, float dip) {
    if (!it || !g_rt) return nullptr;
    IShellItemImageFactory* f = nullptr;
    if (FAILED(it->QueryInterface(IID_IShellItemImageFactory, (void**)&f))) return nullptr;
    int px = (int)std::lround(dip * g_scale);
    HBITMAP hb = nullptr;
    HRESULT hr = f->GetImage(SIZE{px, px}, SIIGBF_ICONONLY | SIIGBF_BIGGERSIZEOK, &hb);
    f->Release();
    if (FAILED(hr) || !hb) return nullptr;
    ID2D1Bitmap* b = BitmapFromHBITMAP(hb);
    DeleteObject(hb);
    return b;
}

static ID2D1Bitmap* AppIcon(App& a) {
    if (!a.iconTried) { a.iconTried = true; a.icon = IconFromItem(a.item, 32); }
    return a.icon;
}

static ID2D1Bitmap* LoadPng(const std::wstring& path) {
    if (!g_wic || !g_rt || GetFileAttributesW(path.c_str()) == INVALID_FILE_ATTRIBUTES) return nullptr;
    IWICBitmapDecoder* dec = nullptr; IWICBitmapFrameDecode* fr = nullptr; IWICFormatConverter* cv = nullptr;
    ID2D1Bitmap* bmp = nullptr;
    if (SUCCEEDED(g_wic->CreateDecoderFromFilename(path.c_str(), nullptr, GENERIC_READ, WICDecodeMetadataCacheOnLoad, &dec)) &&
        SUCCEEDED(dec->GetFrame(0, &fr)) && SUCCEEDED(g_wic->CreateFormatConverter(&cv)) &&
        SUCCEEDED(cv->Initialize(fr, GUID_WICPixelFormat32bppPBGRA, WICBitmapDitherTypeNone, nullptr, 0, WICBitmapPaletteTypeMedianCut)))
        g_rt->CreateBitmapFromWicBitmap(cv, nullptr, &bmp);
    SafeRelease(cv); SafeRelease(fr); SafeRelease(dec);
    return bmp;
}

static void DropDeviceBitmaps() {
    for (auto& a : g_apps) { SafeRelease(a.icon); a.iconTried = false; }
    for (auto& r : g_recent) { SafeRelease(r.icon); r.iconTried = false; }
    SafeRelease(g_avatar); g_avatarTried = false;
    g_preloadPos = 0;
}

// ------------------------------------------------------------------------------------------------
// Applications (dossier virtuel « shell:AppsFolder » = toutes les applis, bureau et Store)
// ------------------------------------------------------------------------------------------------
static const GUID kBHID_EnumItems = {0x94f60519, 0x2850, 0x4924, {0xaa, 0x5a, 0xd1, 0x5e, 0x84, 0x86, 0x80, 0x39}};

static int FindApp(const std::wstring& id) {
    for (size_t i = 0; i < g_apps.size(); i++) if (_wcsicmp(g_apps[i].id.c_str(), id.c_str()) == 0) return (int)i;
    return -1;
}

static void EnumApps() {
    IShellItem* folder = nullptr;
    if (FAILED(SHCreateItemFromParsingName(L"shell:AppsFolder", nullptr, IID_IShellItem, (void**)&folder))) { Log(L"AppsFolder introuvable"); return; }
    IEnumShellItems* en = nullptr;
    if (FAILED(folder->BindToHandler(nullptr, kBHID_EnumItems, IID_IEnumShellItems, (void**)&en))) { folder->Release(); Log(L"Enumeration impossible"); return; }
    std::vector<App> fresh;
    IShellItem* it = nullptr;
    while (en->Next(1, &it, nullptr) == S_OK) {
        LPWSTR nm = nullptr, pid = nullptr;
        if (SUCCEEDED(it->GetDisplayName(SIGDN_NORMALDISPLAY, &nm)) && SUCCEEDED(it->GetDisplayName(SIGDN_PARENTRELATIVEPARSING, &pid)) && nm && *nm) {
            App a; a.name = nm; a.id = pid;
            a.fold = Fold(a.name);
            a.idFold = Fold(a.id);
            // Le raccourci « Démarrer » de la barre des tâches lance LiteStart lui-même : inutile dans la liste
            size_t L = a.idFold.size();
            if (a.idFold.find(L"litestart") != std::wstring::npos || (L >= 13 && a.idFold.compare(L - 13, 13, L"\\demarrer.lnk") == 0)) {
                CoTaskMemFree(nm); CoTaskMemFree(pid); it->Release(); continue;
            }
            a.item = it; it->AddRef();
            wchar_t c = a.fold.empty() ? L'#' : a.fold[0];
            a.letter = (c >= L'a' && c <= L'z') ? (wchar_t)(c - 32) : L'#';
            fresh.push_back(a);
        }
        CoTaskMemFree(nm); CoTaskMemFree(pid);
        it->Release();
    }
    en->Release(); folder->Release();
    std::sort(fresh.begin(), fresh.end(), [](const App& x, const App& y) {
        if ((x.letter == L'#') != (y.letter == L'#')) return x.letter == L'#';
        return CompareStringEx(LOCALE_NAME_USER_DEFAULT, LINGUISTIC_IGNORECASE, x.name.c_str(), -1, y.name.c_str(), -1, nullptr, nullptr, 0) == CSTR_LESS_THAN;
    });
    // On garde les icônes déjà chargées
    for (auto& a : fresh) {
        int o = FindApp(a.id);
        if (o >= 0 && g_apps[o].iconTried) { a.icon = g_apps[o].icon; a.iconTried = true; g_apps[o].icon = nullptr; }
    }
    for (auto& a : g_apps) { SafeRelease(a.item); SafeRelease(a.icon); }
    g_apps.swap(fresh);
    g_enumTick = GetTickCount();
    g_preloadPos = 0;
}

static std::wstring PinsFile() { return AppDataDir() + L"\\epingles.txt"; }
// Épingles par défaut (aucun fichier) : recalculées à chaque ouverture, car à la première session
// une partie des applis n'est pas encore enregistrée quand LiteStart démarre
static bool g_defaultPins = false;

static void SavePins() {
    g_defaultPins = false;
    std::string out;
    for (auto& id : g_pins) {
        int n = WideCharToMultiByte(CP_UTF8, 0, id.c_str(), -1, nullptr, 0, nullptr, nullptr);
        std::string s(n, '\0'); WideCharToMultiByte(CP_UTF8, 0, id.c_str(), -1, &s[0], n, nullptr, nullptr);
        s.resize(n - 1); out += s + "\r\n";
    }
    HANDLE f = CreateFileW(PinsFile().c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS, 0, nullptr);
    if (f == INVALID_HANDLE_VALUE) return;
    DWORD w; WriteFile(f, out.data(), (DWORD)out.size(), &w, nullptr); CloseHandle(f);
}

static bool LoadPins() {
    HANDLE f = CreateFileW(PinsFile().c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr, OPEN_EXISTING, 0, nullptr);
    if (f == INVALID_HANDLE_VALUE) return false;
    DWORD sz = GetFileSize(f, nullptr), r = 0;
    std::string data(sz, '\0');
    ReadFile(f, &data[0], sz, &r, nullptr); CloseHandle(f);
    int n = MultiByteToWideChar(CP_UTF8, 0, data.data(), (int)r, nullptr, 0);
    std::wstring w(n, L'\0'); MultiByteToWideChar(CP_UTF8, 0, data.data(), (int)r, &w[0], n);
    g_pins.clear();
    size_t p = 0;
    while (p < w.size()) {
        size_t e = w.find_first_of(L"\r\n", p);
        std::wstring line = w.substr(p, e == std::wstring::npos ? std::wstring::npos : e - p);
        if (!line.empty() && line[0] == 0xFEFF) line.erase(0, 1);
        if (!line.empty()) g_pins.push_back(line);
        if (e == std::wstring::npos) break;
        p = e + 1;
    }
    g_defaultPins = false;
    return true;
}

// Liste par défaut : on cherche d'abord l'identifiant, sinon le nom affiché
static void DefaultPins() {
    g_pins.clear();
    for (auto& d : kDefaultPins) {
        int i = d.id[0] ? FindApp(d.id) : -1;
        if (i < 0) {
            std::wstring want = Fold(d.name);
            for (size_t k = 0; k < g_apps.size(); k++) if (g_apps[k].fold == want) { i = (int)k; break; }
        }
        if (i >= 0 && std::find(g_pins.begin(), g_pins.end(), g_apps[i].id) == g_pins.end()) g_pins.push_back(g_apps[i].id);
    }
    g_defaultPins = true;
}

static std::vector<int> VisiblePins() {
    std::vector<int> v;
    for (auto& id : g_pins) { int i = FindApp(id); if (i >= 0) v.push_back(i); }
    return v;
}

static bool IsPinned(const std::wstring& id) {
    for (auto& p : g_pins) if (_wcsicmp(p.c_str(), id.c_str()) == 0) return true;
    return false;
}

// ------------------------------------------------------------------------------------------------
// Fichiers récents (« Recommandé »)
// ------------------------------------------------------------------------------------------------
static std::wstring RelTime(FILETIME ft) {
    FILETIME nowFt; GetSystemTimeAsFileTime(&nowFt);
    ULARGE_INTEGER a{}, b{}; a.LowPart = ft.dwLowDateTime; a.HighPart = ft.dwHighDateTime;
    b.LowPart = nowFt.dwLowDateTime; b.HighPart = nowFt.dwHighDateTime;
    long long sec = b.QuadPart > a.QuadPart ? (long long)((b.QuadPart - a.QuadPart) / 10000000ULL) : 0;
    FILETIME lf, ln; SYSTEMTIME st, sn;
    FileTimeToLocalFileTime(&ft, &lf); FileTimeToSystemTime(&lf, &st);
    FileTimeToLocalFileTime(&nowFt, &ln); FileTimeToSystemTime(&ln, &sn);
    wchar_t buf[64];
    if (sec < 60) return L"À l'instant";
    if (sec < 3600) { swprintf(buf, 64, L"Il y a %lld min", sec / 60); return buf; }
    bool sameDay = st.wYear == sn.wYear && st.wMonth == sn.wMonth && st.wDay == sn.wDay;
    if (sameDay) { swprintf(buf, 64, L"Il y a %lld h", sec / 3600); return buf; }
    if (sec < 2 * 86400) {
        // hier ?
        ULARGE_INTEGER y = b; y.QuadPart -= 864000000000ULL;
        FILETIME yf{y.LowPart, y.HighPart}, yl; SYSTEMTIME sy;
        FileTimeToLocalFileTime(&yf, &yl); FileTimeToSystemTime(&yl, &sy);
        if (sy.wYear == st.wYear && sy.wMonth == st.wMonth && sy.wDay == st.wDay) {
            swprintf(buf, 64, L"Hier à %02u:%02u", st.wHour, st.wMinute); return buf;
        }
    }
    static const wchar_t* mois[] = {L"janv.", L"févr.", L"mars", L"avr.", L"mai", L"juin", L"juil.", L"août", L"sept.", L"oct.", L"nov.", L"déc."};
    if (st.wYear == sn.wYear) swprintf(buf, 64, L"%u %ls", st.wDay, mois[(st.wMonth + 11) % 12]);
    else swprintf(buf, 64, L"%u %ls %u", st.wDay, mois[(st.wMonth + 11) % 12], st.wYear);
    return buf;
}

static void LoadRecent() {
    for (auto& r : g_recent) { SafeRelease(r.item); SafeRelease(r.icon); }
    g_recent.clear();
    wchar_t dir[MAX_PATH];
    if (FAILED(SHGetFolderPathW(nullptr, CSIDL_RECENT, nullptr, 0, dir))) return;
    struct E { std::wstring path; FILETIME ft; };
    std::vector<E> all;
    WIN32_FIND_DATAW fd;
    HANDLE h = FindFirstFileW((std::wstring(dir) + L"\\*.lnk").c_str(), &fd);
    if (h == INVALID_HANDLE_VALUE) return;
    do { all.push_back({std::wstring(dir) + L"\\" + fd.cFileName, fd.ftLastWriteTime}); } while (FindNextFileW(h, &fd));
    FindClose(h);
    std::sort(all.begin(), all.end(), [](const E& x, const E& y) { return CompareFileTime(&x.ft, &y.ft) > 0; });
    IShellLinkW* sl = nullptr;
    if (FAILED(CoCreateInstance(CLSID_ShellLink, nullptr, CLSCTX_INPROC_SERVER, IID_IShellLinkW, (void**)&sl))) return;
    IPersistFile* pf = nullptr;
    sl->QueryInterface(IID_IPersistFile, (void**)&pf);
    for (size_t i = 0; i < all.size() && i < 40 && g_recent.size() < 6 && pf; i++) {
        if (FAILED(pf->Load(all[i].path.c_str(), STGM_READ))) continue;
        wchar_t target[MAX_PATH] = L"";
        if (sl->GetPath(target, MAX_PATH, nullptr, SLGP_RAWPATH) != S_OK || !target[0]) continue;
        wchar_t exp[MAX_PATH]; ExpandEnvironmentStringsW(target, exp, MAX_PATH);
        DWORD at = GetFileAttributesW(exp);
        if (at == INVALID_FILE_ATTRIBUTES || (at & FILE_ATTRIBUTE_DIRECTORY)) continue;
        Recent r; r.lnk = all[i].path; r.name = PathFindFileNameW(exp); r.sub = RelTime(all[i].ft);
        SHCreateItemFromParsingName(exp, nullptr, IID_IShellItem, (void**)&r.item);
        g_recent.push_back(r);
    }
    SafeRelease(pf); SafeRelease(sl);
}

// ------------------------------------------------------------------------------------------------
// Utilisateur
// ------------------------------------------------------------------------------------------------
static std::wstring UserSid() {
    HANDLE tok = nullptr; std::wstring s;
    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &tok)) return s;
    BYTE buf[256]; DWORD len = 0;
    if (GetTokenInformation(tok, TokenUser, buf, sizeof(buf), &len)) {
        LPWSTR str = nullptr;
        if (ConvertSidToStringSidW(((TOKEN_USER*)buf)->User.Sid, &str)) { s = str; LocalFree(str); }
    }
    CloseHandle(tok);
    return s;
}

static void LoadUser() {
    wchar_t nm[256]; ULONG n = 256;
    if (GetUserNameExW(NameDisplay, nm, &n) && nm[0]) g_userName = nm;
    else { DWORD m = 256; if (GetUserNameW(nm, &m)) g_userName = nm; }
}

static ID2D1Bitmap* Avatar() {
    if (g_avatarTried) return g_avatar;
    g_avatarTried = true;
    std::wstring key = L"SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\AccountPicture\\Users\\" + UserSid();
    wchar_t path[MAX_PATH]; DWORD sz = sizeof(path);
    if (RegGetValueW(HKEY_LOCAL_MACHINE, key.c_str(), L"Image96", RRF_RT_REG_SZ, nullptr, path, &sz) == ERROR_SUCCESS)
        g_avatar = LoadPng(path);
    if (!g_avatar) {
        wchar_t pd[MAX_PATH]; ExpandEnvironmentStringsW(L"%ProgramData%\\Microsoft\\User Account Pictures\\user-48.png", pd, MAX_PATH);
        g_avatar = LoadPng(pd);
    }
    return g_avatar;
}

// ------------------------------------------------------------------------------------------------
// Recherche
// ------------------------------------------------------------------------------------------------
static void BuildResults() {
    g_results.clear();
    std::wstring q = Fold(g_query);
    while (!q.empty() && q.back() == L' ') q.pop_back();
    while (!q.empty() && q[0] == L' ') q.erase(0, 1);
    if (q.empty()) return;
    struct S { int score; Result r; };
    std::vector<S> apps, sets;
    for (size_t i = 0; i < g_apps.size(); i++) {
        const App& a = g_apps[i];
        int sc = -1;
        if (a.fold.compare(0, q.size(), q) == 0) sc = 0;
        else if (StartsWord(a.fold, q)) sc = 1;
        else if (a.fold.find(q) != std::wstring::npos) sc = 2;
        else if (q.size() >= 3 && a.idFold.find(q) != std::wstring::npos) sc = 3;   // ex. « notepad », « cmd »
        if (sc >= 0) apps.push_back({sc, {0, (int)i}});
    }
    for (int i = 0; i < (int)_countof(kSettings); i++) {
        std::wstring nf = Fold(kSettings[i].name), kf = Fold(kSettings[i].keys);
        int sc = -1;
        if (nf.compare(0, q.size(), q) == 0) sc = 0;
        else if (StartsWord(nf, q)) sc = 1;
        else if (StartsWord(kf, q)) sc = 2;
        if (sc >= 0) sets.push_back({sc, {1, i}});
    }
    auto byScore = [](const S& x, const S& y) { return x.score < y.score; };
    std::stable_sort(apps.begin(), apps.end(), byScore);
    std::stable_sort(sets.begin(), sets.end(), byScore);
    // Meilleure correspondance : appli prioritaire à score égal
    bool setFirst = !sets.empty() && (apps.empty() || sets[0].score < apps[0].score);
    if (setFirst) { g_results.push_back(sets[0].r); sets.erase(sets.begin()); }
    for (size_t i = 0; i < apps.size() && i < (setFirst ? 6u : 7u); i++) g_results.push_back(apps[i].r);
    for (size_t i = 0; i < sets.size() && i < 3; i++) g_results.push_back(sets[i].r);
    g_results.push_back({2, 0});
}

// ------------------------------------------------------------------------------------------------
// Rendu Direct2D
// ------------------------------------------------------------------------------------------------
static IDWriteTextFormat* MakeFormat(const wchar_t* family, DWRITE_FONT_WEIGHT w, float size,
                                     DWRITE_TEXT_ALIGNMENT align, bool trim) {
    IDWriteTextFormat* f = nullptr;
    g_dw->CreateTextFormat(family, nullptr, w, DWRITE_FONT_STYLE_NORMAL, DWRITE_FONT_STRETCH_NORMAL, size, L"fr-FR", &f);
    if (!f) return nullptr;
    f->SetTextAlignment(align);
    f->SetParagraphAlignment(DWRITE_PARAGRAPH_ALIGNMENT_CENTER);
    f->SetWordWrapping(DWRITE_WORD_WRAPPING_NO_WRAP);
    if (trim) {
        IDWriteInlineObject* sign = nullptr;
        g_dw->CreateEllipsisTrimmingSign(f, &sign);
        DWRITE_TRIMMING t{DWRITE_TRIMMING_GRANULARITY_CHARACTER, 0, 0};
        f->SetTrimming(&t, sign);
        SafeRelease(sign);
    }
    return f;
}

static void CreateFormats() {
    const wchar_t* ui = L"Segoe UI";
    const wchar_t* mdl = L"Segoe MDL2 Assets";
    tfHeader = MakeFormat(ui, DWRITE_FONT_WEIGHT_SEMI_BOLD, 14, DWRITE_TEXT_ALIGNMENT_LEADING, true);
    tfLabel  = MakeFormat(ui, DWRITE_FONT_WEIGHT_NORMAL, 12, DWRITE_TEXT_ALIGNMENT_CENTER, true);
    tfBody   = MakeFormat(ui, DWRITE_FONT_WEIGHT_NORMAL, 13, DWRITE_TEXT_ALIGNMENT_LEADING, true);
    tfSmall  = MakeFormat(ui, DWRITE_FONT_WEIGHT_NORMAL, 11.5f, DWRITE_TEXT_ALIGNMENT_LEADING, true);
    tfSearch = MakeFormat(ui, DWRITE_FONT_WEIGHT_NORMAL, 13, DWRITE_TEXT_ALIGNMENT_LEADING, true);
    tfBig    = MakeFormat(ui, DWRITE_FONT_WEIGHT_SEMI_BOLD, 15, DWRITE_TEXT_ALIGNMENT_LEADING, true);
    tfBtn    = MakeFormat(ui, DWRITE_FONT_WEIGHT_NORMAL, 12, DWRITE_TEXT_ALIGNMENT_LEADING, false);
    tfLetter = MakeFormat(ui, DWRITE_FONT_WEIGHT_SEMI_BOLD, 13, DWRITE_TEXT_ALIGNMENT_LEADING, false);
    tfGlyph  = MakeFormat(mdl, DWRITE_FONT_WEIGHT_NORMAL, 16, DWRITE_TEXT_ALIGNMENT_CENTER, false);
    tfGlyphS = MakeFormat(mdl, DWRITE_FONT_WEIGHT_NORMAL, 9, DWRITE_TEXT_ALIGNMENT_CENTER, false);
}

static bool EnsureTarget() {
    if (g_rt && g_rtScale == g_scale) return true;
    SafeRelease(g_br); SafeRelease(g_rt);
    DropDeviceBitmaps();
    D2D1_RENDER_TARGET_PROPERTIES p = D2D1::RenderTargetProperties(
        D2D1_RENDER_TARGET_TYPE_DEFAULT, D2D1::PixelFormat(DXGI_FORMAT_B8G8R8A8_UNORM, D2D1_ALPHA_MODE_PREMULTIPLIED),
        96.f * g_scale, 96.f * g_scale);
    if (FAILED(g_d2d->CreateDCRenderTarget(&p, &g_rt))) { Log(L"CreateDCRenderTarget a échoué"); return false; }
    g_rt->SetTextAntialiasMode(D2D1_TEXT_ANTIALIAS_MODE_GRAYSCALE);
    g_rt->CreateSolidColorBrush(White(1), &g_br);
    g_rtScale = g_scale;
    return true;
}

static bool EnsureSurface() {
    int w = (int)std::ceil((MW + 2 * SH) * g_scale), h = (int)std::ceil((MH + 2 * SH) * g_scale);
    if (g_dib && w == g_bw && h == g_bh) return true;
    if (g_dib) DeleteObject(g_dib);
    BITMAPINFO bi{}; bi.bmiHeader.biSize = sizeof(BITMAPINFOHEADER);
    bi.bmiHeader.biWidth = w; bi.bmiHeader.biHeight = -h; bi.bmiHeader.biPlanes = 1;
    bi.bmiHeader.biBitCount = 32; bi.bmiHeader.biCompression = BI_RGB;
    void* bits = nullptr;
    g_dib = CreateDIBSection(g_memdc, &bi, DIB_RGB_COLORS, &bits, nullptr, 0);
    if (!g_dib) return false;
    SelectObject(g_memdc, g_dib);
    g_bw = w; g_bh = h;
    return true;
}

static D2D1_RECT_F R(float l, float t, float r, float b) { return D2D1::RectF(l, t, r, b); }
static void Fill(D2D1_RECT_F r, float rad, D2D1_COLOR_F c) {
    g_br->SetColor(c);
    if (rad > 0) g_rt->FillRoundedRectangle(D2D1::RoundedRect(r, rad, rad), g_br); else g_rt->FillRectangle(r, g_br);
}
static void Text(const std::wstring& s, IDWriteTextFormat* f, D2D1_RECT_F r, D2D1_COLOR_F c) {
    if (!f || s.empty()) return;
    g_br->SetColor(c);
    g_rt->DrawTextW(s.c_str(), (UINT32)s.size(), f, r, g_br, D2D1_DRAW_TEXT_OPTIONS_CLIP);
}
static void AddHit(D2D1_RECT_F r, int kind, int idx) { g_hits.push_back({r, kind, idx}); }
static bool Hover(int kind, int idx) { return g_hoverKind == kind && g_hoverIdx == idx; }
static void HoverBg(D2D1_RECT_F r, int kind, int idx, float rad = 4) {
    if (Hover(kind, idx)) Fill(r, rad, White(g_downKind == kind && g_downIdx == idx ? 0.04f : 0.065f));
}

static void DrawIcon(ID2D1Bitmap* b, float x, float y, float size, const std::wstring& fallbackName) {
    if (b) { g_rt->DrawBitmap(b, R(x, y, x + size, y + size), 1.f, D2D1_BITMAP_INTERPOLATION_MODE_LINEAR); return; }
    Fill(R(x, y, x + size, y + size), 6, White(0.10f));
    if (!fallbackName.empty()) Text(std::wstring(1, fallbackName[0]), tfLetter, R(x, y, x + size, y + size), White(0.8f));
}

// Bouton « pilule » à droite d'un titre de section (« Toutes les applications > », « < Retour », « Plus > »)
static void PillButton(const std::wstring& label, bool chevronLeft, float right, float top, int kind) {
    float tw = TextWidth(label, tfBtn);
    float w = tw + 34, l = right - w;
    D2D1_RECT_F r = R(l, top, right, top + 26);
    Fill(r, 4, White(Hover(kind, 0) ? 0.10f : 0.06f));
    if (chevronLeft) {
        Text(L"\uE76B", tfGlyphS, R(l + 6, top, l + 22, top + 26), White(0.9f));
        Text(label, tfBtn, R(l + 22, top, right - 8, top + 26), White(1));
    } else {
        Text(label, tfBtn, R(l + 10, top, right - 22, top + 26), White(1));
        Text(L"\uE76C", tfGlyphS, R(right - 22, top, right - 6, top + 26), White(0.9f));
    }
    AddHit(r, kind, 0);
}

static void DrawHome() {
    Text(L"Épinglé", tfHeader, R(52, 86, 300, 114), White(1));
    PillButton(L"Toutes les applications", false, MW - 52, 88, H_ALLBTN);

    std::vector<int> pins = VisiblePins();
    int per = COLS * ROWS, pages = std::max(1, (int)((pins.size() + per - 1) / per));
    if (g_page >= pages) g_page = pages - 1;
    for (int k = 0; k < per; k++) {
        size_t pi = (size_t)g_page * per + k;
        if (pi >= pins.size()) break;
        App& a = g_apps[pins[pi]];
        float x = GX + (k % COLS) * TW, y = GY + (k / COLS) * TH;
        D2D1_RECT_F r = R(x + 2, y + 2, x + TW - 2, y + TH - 2);
        HoverBg(r, H_PIN, (int)pi);
        DrawIcon(AppIcon(a), x + (TW - 32) / 2, y + 14, 32, a.name);
        Text(a.name, tfLabel, R(x + 4, y + 50, x + TW - 4, y + 72), White(1));
        AddHit(r, H_PIN, (int)pi);
    }
    if (pages > 1) {   // points de pagination, à droite de la grille
        float cy = GY + ROWS * TH / 2 - (pages - 1) * 8;
        for (int p = 0; p < pages; p++) {
            D2D1_ELLIPSE e = D2D1::Ellipse(D2D1::Point2F(MW - 20, cy + p * 16), 2.5f, 2.5f);
            g_br->SetColor(White(p == g_page ? 0.95f : 0.35f));
            g_rt->FillEllipse(e, g_br);
            AddHit(R(MW - 30, cy + p * 16 - 8, MW - 10, cy + p * 16 + 8), H_PAGEDOT, p);
        }
    }

    float ry = GY + ROWS * TH + 18;
    Text(L"Recommandé", tfHeader, R(52, ry, 300, ry + 28), White(1));
    PillButton(L"Plus", false, MW - 52, ry + 1, H_MOREBTN);
    ry += 38;
    if (g_recent.empty()) {
        Text(L"Vos fichiers récents s'afficheront ici.", tfBody, R(52, ry, MW - 52, ry + 32), White(0.6f));
    }
    for (size_t i = 0; i < g_recent.size(); i++) {
        Recent& rc = g_recent[i];
        float x = GX + (i % 2) * (TW * 3), y = ry + (i / 2) * 56;
        D2D1_RECT_F r = R(x + 2, y, x + TW * 3 - 6, y + 52);
        HoverBg(r, H_REC, (int)i);
        if (!rc.iconTried) { rc.iconTried = true; rc.icon = IconFromItem(rc.item, 32); }
        DrawIcon(rc.icon, x + 12, y + 10, 32, rc.name);
        Text(rc.name, tfBody, R(x + 56, y + 7, x + TW * 3 - 14, y + 27), White(1));
        Text(rc.sub, tfSmall, R(x + 56, y + 26, x + TW * 3 - 14, y + 44), White(0.62f));
        AddHit(r, H_REC, (int)i);
    }
}

static void DrawAll() {
    Text(L"Toutes les applications", tfHeader, R(52, 86, 400, 114), White(1));
    PillButton(L"Retour", true, MW - 52, 88, H_BACKBTN);
    g_rt->PushAxisAlignedClip(R(0, LIST_T, MW, LIST_B), D2D1_ANTIALIAS_MODE_ALIASED);
    float y = LIST_T - g_scroll;
    wchar_t cur = 0;
    for (size_t i = 0; i < g_apps.size(); i++) {
        App& a = g_apps[i];
        if (a.letter != cur) {
            cur = a.letter;
            if (y + 36 > LIST_T && y < LIST_B) Text(std::wstring(1, cur), tfLetter, R(GX + 20, y + 4, GX + 120, y + 34), White(0.85f));
            y += 36;
        }
        if (y + 40 > LIST_T && y < LIST_B) {
            D2D1_RECT_F r = R(GX + 2, y, MW - GX - 2, y + 38);
            HoverBg(r, H_APPROW, (int)i);
            DrawIcon(AppIcon(a), GX + 20, y + 7, 24, a.name);
            Text(a.name, tfBody, R(GX + 56, y, MW - GX - 12, y + 38), White(1));
            D2D1_RECT_F vis = R(r.left, std::max(r.top, LIST_T), r.right, std::min(r.bottom, LIST_B));
            if (vis.bottom > vis.top) AddHit(vis, H_APPROW, (int)i);
        }
        y += 40;
    }
    g_rt->PopAxisAlignedClip();
    float total = y + g_scroll - LIST_T, view = LIST_B - LIST_T;
    g_scrollMax = std::max(0.f, total - view);
    if (g_scrollMax > 0) {   // barre de défilement fine
        float h = std::max(30.f, view * view / total), t = LIST_T + (view - h) * (g_scroll / g_scrollMax);
        Fill(R(MW - 10, t, MW - 7, t + h), 1.5f, White(0.35f));
    }
}

static void DrawResultRow(const Result& res, int n, float y, float h, bool big) {
    D2D1_RECT_F r = R(GX + 2, y, MW - GX - 2, y + h);
    bool sel = n == g_sel;
    if (sel) {
        Fill(r, 4, White(0.085f));
        Fill(R(r.left, y + h / 2 - 8, r.left + 3, y + h / 2 + 8), 1.5f, Rgb(C_ACCENT));
    } else HoverBg(r, H_RESULT, n);
    float isz = big ? 32 : 24, ix = GX + 18, tx = GX + (big ? 64 : 56);
    std::wstring name, kind;
    if (res.type == 0) {
        App& a = g_apps[res.idx];
        DrawIcon(AppIcon(a), ix, y + (h - isz) / 2, isz, a.name);
        name = a.name; kind = L"Application";
    } else {
        const wchar_t* glyph = res.type == 1 ? L"\uE713" : L"\uE721";
        Fill(R(ix, y + (h - isz) / 2, ix + isz, y + (h + isz) / 2), 6, White(0.08f));
        Text(glyph, tfGlyph, R(ix, y + (h - isz) / 2, ix + isz, y + (h + isz) / 2), White(0.95f));
        if (res.type == 1) { name = kSettings[res.idx].name; kind = L"Paramètres"; }
        else { name = L"Rechercher « " + g_query + L" » dans les fichiers"; kind = L"Explorateur de fichiers"; }
    }
    if (big) {
        Text(name, tfBig, R(tx, y + 10, MW - GX - 14, y + 34), White(1));
        Text(kind, tfSmall, R(tx, y + 33, MW - GX - 14, y + 52), White(0.62f));
    } else {
        Text(name, tfBody, R(tx, y, MW - GX - 14, y + h), White(1));
    }
    AddHit(r, H_RESULT, n);
}

static void DrawSearch() {
    float y = 84;
    if (g_results.empty()) return;
    Text(L"Meilleure correspondance", tfSmall, R(52, y, 400, y + 20), White(0.7f)); y += 22;
    DrawResultRow(g_results[0], 0, y, 62, true); y += 70;
    int lastType = -1;
    for (int n = 1; n < (int)g_results.size(); n++) {
        const Result& res = g_results[n];
        if (res.type != lastType && res.type != 2) {
            if (y + 22 + 40 > LIST_B) break;
            Text(res.type == 0 ? L"Applications" : L"Paramètres", tfSmall, R(52, y + 2, 400, y + 22), White(0.7f));
            y += 24;
        }
        if (res.type == 2) y += 6;
        if (y + 40 > LIST_B && res.type != 2) continue;
        if (res.type == 2) y = std::min(y, LIST_B - 40);
        lastType = res.type;
        DrawResultRow(res, n, y, 40, false);
        y += 42;
    }
}

// Icône « dossier » dessinée (le glyphe Explorateur n'existe pas dans Segoe MDL2 Assets de Windows 10)
static void FolderIcon(float cx, float cy, D2D1_COLOR_F col) {
    ID2D1PathGeometry* g = nullptr; ID2D1GeometrySink* k = nullptr;
    if (FAILED(g_d2d->CreatePathGeometry(&g))) return;
    if (SUCCEEDED(g->Open(&k))) {
        float x0 = cx - 8.5f, x1 = cx + 8.5f, y0 = cy - 7, y1 = cy + 7;
        k->BeginFigure(D2D1::Point2F(x0, y0 + 1.5f), D2D1_FIGURE_BEGIN_HOLLOW);
        D2D1_POINT_2F pts[] = {{x0 + 1.5f, y0}, {x0 + 6, y0}, {x0 + 8, y0 + 2.5f}, {x1 - 1.5f, y0 + 2.5f}, {x1, y0 + 4},
                               {x1, y1 - 1.5f}, {x1 - 1.5f, y1}, {x0 + 1.5f, y1}, {x0, y1 - 1.5f}};
        k->AddLines(pts, 9);
        k->EndFigure(D2D1_FIGURE_END_CLOSED);
        k->BeginFigure(D2D1::Point2F(x0, y0 + 5), D2D1_FIGURE_BEGIN_HOLLOW);
        k->AddLine(D2D1::Point2F(x1, y0 + 5));
        k->EndFigure(D2D1_FIGURE_END_OPEN);
        k->Close(); k->Release();
        g_br->SetColor(col);
        g_rt->DrawGeometry(g, g_br, 1.1f);
    }
    g->Release();
}

static void DrawBottom() {
    // Utilisateur
    float nw = std::min(220.f, TextWidth(g_userName, tfBtn));
    D2D1_RECT_F ur = R(36, BOT + 10, 36 + 16 + 32 + 10 + nw + 14, MH - 10);
    HoverBg(ur, H_USER, 0);
    D2D1_ELLIPSE e = D2D1::Ellipse(D2D1::Point2F(68, BOT + 32), 16, 16);
    if (ID2D1Bitmap* av = Avatar()) {
        ID2D1BitmapBrush* bb = nullptr;
        if (SUCCEEDED(g_rt->CreateBitmapBrush(av, &bb))) {
            D2D1_SIZE_F s = av->GetSize();
            bb->SetTransform(D2D1::Matrix3x2F::Scale(32 / s.width, 32 / s.height) * D2D1::Matrix3x2F::Translation(52, BOT + 16));
            bb->SetInterpolationMode(D2D1_BITMAP_INTERPOLATION_MODE_LINEAR);
            g_rt->FillEllipse(e, bb);
            bb->Release();
        }
    } else {
        g_br->SetColor(White(0.15f)); g_rt->FillEllipse(e, g_br);
        Text(L"\uE77B", tfGlyph, R(52, BOT + 16, 84, BOT + 48), White(0.9f));
    }
    Text(g_userName, tfBtn, R(94, BOT, 94 + nw + 2, MH), White(1));
    AddHit(ur, H_USER, 0);
    // Explorateur, Paramètres, Alimentation
    struct B { const wchar_t* g; int kind; float x; } bs[] = {
        {L"", H_EXPLORER, MW - 52 - 40 - 8 - 40 - 8 - 40}, {L"\uE713", H_SETTINGS, MW - 52 - 40 - 8 - 40}, {L"\uE7E8", H_POWER, MW - 52 - 40}};
    for (auto& b : bs) {
        D2D1_RECT_F r = R(b.x, BOT + 12, b.x + 40, BOT + 52);
        HoverBg(r, b.kind, 0);
        if (b.kind == H_EXPLORER) FolderIcon(b.x + 20, BOT + 32, White(0.95f));
        else Text(b.g, tfGlyph, r, White(0.95f));
        AddHit(r, b.kind, 0);
    }
}

static void Render() {
    if (!EnsureTarget() || !EnsureSurface()) return;
    RECT rc{0, 0, g_bw, g_bh};
    if (FAILED(g_rt->BindDC(g_memdc, &rc))) return;
    g_rt->BeginDraw();
    g_rt->SetTransform(D2D1::Matrix3x2F::Identity());
    g_rt->Clear(D2D1::ColorF(0, 0, 0, 0));
    g_hits.clear();
    // Ombre douce (anneaux superposés)
    for (int i = (int)SH - 2; i >= 1; i--) {
        float k = 1.f - i / SH;
        g_br->SetColor(D2D1::ColorF(0, 0, 0, 0.026f * k));
        g_rt->FillRoundedRectangle(D2D1::RoundedRect(R(SH - i, SH - i + 6, SH + MW + i, SH + MH + i + 2), RAD + i, RAD + i), g_br);
    }
    g_rt->SetTransform(D2D1::Matrix3x2F::Translation(SH, SH));
    // Fond, barre du bas, bordure
    Fill(R(0, 0, MW, MH), RAD, Rgb(C_BG, 0.985f));
    Fill(R(0, BOT, MW, MH), RAD, Rgb(C_BOTTOM, 0.985f));
    Fill(R(0, BOT, MW, BOT + RAD), 0, Rgb(C_BOTTOM, 0.985f));
    Fill(R(0, BOT, MW, BOT + 1), 0, White(0.06f));
    g_br->SetColor(White(0.10f));
    g_rt->DrawRoundedRectangle(D2D1::RoundedRect(R(0.5f, 0.5f, MW - 0.5f, MH - 0.5f), RAD, RAD), g_br, 1.f);
    // Zone de recherche
    D2D1_RECT_F sb = R(32, 26, MW - 32, 62);
    Fill(sb, 18, Rgb(C_SEARCH));
    g_br->SetColor(White(g_query.empty() ? 0.07f : 0.12f));
    g_rt->DrawRoundedRectangle(D2D1::RoundedRect(R(32.5f, 26.5f, MW - 32.5f, 61.5f), 17.5f, 17.5f), g_br, 1.f);
    Text(L"\uE721", tfGlyph, R(44, 26, 72, 62), White(0.75f));
    if (g_query.empty()) {
        Text(L"Rechercher des applications, des paramètres et des documents", tfSearch, R(76, 26, MW - 48, 62), White(0.55f));
    } else {
        Text(g_query, tfSearch, R(76, 26, MW - 48, 62), White(1));
        float cx = std::min(MW - 50.f, 76 + TextWidth(g_query, tfSearch) + 1);
        Fill(R(cx, 35, cx + 1.2f, 53), 0, White(0.95f));
    }
    AddHit(sb, H_SEARCHBOX, 0);
    switch (g_view) {
    case V_HOME: DrawHome(); break;
    case V_ALL: DrawAll(); break;
    case V_SEARCH: DrawSearch(); break;
    }
    DrawBottom();
    HRESULT hr = g_rt->EndDraw();
    if (hr == (HRESULT)D2DERR_RECREATE_TARGET) { SafeRelease(g_br); SafeRelease(g_rt); DropDeviceBitmaps(); }
}

static void Present(float t) {   // t : avancement de l'animation d'ouverture (0 à 1)
    float e = 1.f - std::pow(1.f - std::min(1.f, t), 3.f);
    POINT pt{g_winX, g_winY + (int)std::lround((1.f - e) * 28.f * g_scale)};
    SIZE sz{g_bw, g_bh};
    POINT src{0, 0};
    BLENDFUNCTION bf{AC_SRC_OVER, 0, (BYTE)std::lround(255 * std::min(1.f, e * 1.15f)), AC_SRC_ALPHA};
    HDC sdc = GetDC(nullptr);
    UpdateLayeredWindow(g_hwnd, sdc, &pt, &sz, g_memdc, &src, 0, &bf, ULW_ALPHA);
    ReleaseDC(nullptr, sdc);
}

static void Redraw() { if (g_visible) { Render(); Present(g_animStart ? (GetTickCount() - g_animStart) / 190.f : 1.f); } }

// ------------------------------------------------------------------------------------------------
// Ouverture / fermeture
// ------------------------------------------------------------------------------------------------
static void ForceForeground(HWND h) {
    HWND fg = GetForegroundWindow();
    if (fg == h) return;
    DWORD me = GetCurrentThreadId(), other = fg ? GetWindowThreadProcessId(fg, nullptr) : 0;
    if (other && other != me) AttachThreadInput(me, other, TRUE);
    SetForegroundWindow(h);
    SetFocus(h);
    if (other && other != me) AttachThreadInput(me, other, FALSE);
    if (GetForegroundWindow() != h) SwitchToThisWindow(h, TRUE);
}

static void DbgFg(const wchar_t* what, bool always = false) {
    if (!g_debug && !always) return;
    HWND fg = GetForegroundWindow();
    wchar_t cls[96] = L"", ttl[96] = L"";
    if (fg) { GetClassNameW(fg, cls, 96); GetWindowTextW(fg, ttl, 96); }
    Log(L"%lu %ls : premier plan=%p [%ls] \"%ls\"%ls", GetTickCount(), what, (void*)fg, cls, ttl, fg && IsIconic(fg) ? L" (réduite)" : L"");
}

static void TrimMemory() { SetProcessWorkingSetSize(GetCurrentProcess(), (SIZE_T)-1, (SIZE_T)-1); }

static void Hide() {
    if (!g_visible) return;
    g_visible = false;
    g_hideTick = GetTickCount();
    KillTimer(g_hwnd, TIMER_ANIM);
    KillTimer(g_hwnd, TIMER_WATCH);
    ShowWindow(g_hwnd, SW_HIDE);
    g_query.clear(); g_view = V_HOME; g_results.clear();
    // Liste des applis rafraîchie menu fermé : l'ouverture suivante reste instantanée
    if (GetTickCount() - g_enumTick > 30000) PostMessageW(g_hwnd, WM_APP_REFRESH, 0, 0);
    else TrimMemory();
}

// Fermeture demandée (touche Windows, bouton Démarrer, Échap) : le clavier revient à la fenêtre d'avant, comme sous Windows 11
static void HideRestore() {
    bool mine = GetForegroundWindow() == g_hwnd;
    Hide();
    if (!mine) return;
    HWND back = g_prevFg;
    if (!back || !IsWindow(back) || !IsWindowVisible(back) || IsIconic(back)) back = FindWindowW(L"Shell_TrayWnd", nullptr);
    if (back) SetForegroundWindow(back);
}

// Juste après l'ouverture, la fenêtre d'avant (souvent l'Explorateur, occupé au début de session) peut reprendre
// le premier plan d'elle-même : le menu le reprend alors au lieu de se fermer. Pas si l'utilisateur a agi
// (clic, touche) depuis l'ouverture, ni pour une autre fenêtre que celle d'avant, le Bureau ou la barre des tâches.
static bool IsShellWindow(HWND w) {
    wchar_t cls[64] = L"";
    GetClassNameW(w, cls, 64);
    return !wcscmp(cls, L"Progman") || !wcscmp(cls, L"WorkerW") || !wcscmp(cls, L"Shell_TrayWnd") || !wcscmp(cls, L"Shell_SecondaryTrayWnd");
}
static bool MaybeRetake(HWND fg) {
    if (GetTickCount() - g_showTick > 2500 || g_retakes >= 4) return false;
    LASTINPUTINFO li{sizeof(li)};
    if (GetLastInputInfo(&li) && (int)(li.dwTime - g_showTick) > 300) return false;
    if (fg && fg != g_hwnd && fg != g_prevFg && !IsShellWindow(fg)) return false;
    g_retakes++;
    DbgFg(L"premier plan repris", true);
    PostMessageW(g_hwnd, WM_APP_RETAKE, 0, 0);
    return true;
}

static void Show() {
    if (g_visible) return;
    // Fenêtre à qui rendre le clavier à la fermeture (avant que le menu ne prenne le premier plan)
    DWORD t0 = GetTickCount();
    DbgFg(L"ouverture, avant");
    { HWND pf = GetForegroundWindow(); g_prevFg = (pf && pf != g_hwnd) ? pf : nullptr; }
    POINT cur; GetCursorPos(&cur);
    HMONITOR mon = MonitorFromPoint(cur, MONITOR_DEFAULTTOPRIMARY);
    MONITORINFO mi{sizeof(mi)}; GetMonitorInfoW(mon, &mi);
    UINT dx = 96, dy = 96;
    if (FAILED(GetDpiForMonitor(mon, MDT_EFFECTIVE_DPI, &dx, &dy))) dx = 96;
    g_scale = dx / 96.f;
    if (g_apps.empty()) EnumApps();
    if ((g_pins.empty() || g_defaultPins) && !LoadPins()) DefaultPins();
    LoadRecent();
    g_view = V_HOME; g_query.clear(); g_page = 0; g_scroll = 0; g_sel = 0;
    g_hoverKind = g_downKind = H_NONE;
    Render();
    int wW = mi.rcWork.right - mi.rcWork.left;
    g_winX = mi.rcWork.left + (wW - (int)std::lround(MW * g_scale)) / 2 - (int)std::lround(SH * g_scale);
    g_winY = mi.rcWork.bottom - (int)std::lround((MH + GAP + SH) * g_scale);
    g_visible = true;
    g_animStart = g_showTick = GetTickCount();
    g_retakes = 0;
    Present(0);
    g_showing = true;
    SetWindowPos(g_hwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
    ForceForeground(g_hwnd);
    g_showing = false;
    g_fgAtShow = GetForegroundWindow();
    DbgFg(L"ouverture, après");
    if (g_fgAtShow != g_hwnd) MaybeRetake(g_fgAtShow);
    if (GetTickCount() - t0 > 1000) Log(L"%lu ouverture lente : %lu ms (affichage à %lu ms)", GetTickCount(), GetTickCount() - t0, g_showTick - t0);
    SetTimer(g_hwnd, TIMER_ANIM, 10, nullptr);
    SetTimer(g_hwnd, TIMER_WATCH, 250, nullptr);
}

static void Toggle(bool fromLauncher) {
    if (g_visible) { HideRestore(); return; }
    // Clic sur le bouton Démarrer alors que le menu était ouvert : le clic l'a déjà fermé
    if (fromLauncher && GetTickCount() - g_hideTick < 700) return;
    Show();
}

// ------------------------------------------------------------------------------------------------
// Actions
// ------------------------------------------------------------------------------------------------
static bool g_elevated;

static bool IsElevated() {
    HANDLE tok; TOKEN_ELEVATION e{}; DWORD n = 0;
    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &tok)) return false;
    bool r = GetTokenInformation(tok, TokenElevation, &e, sizeof(e), &n) && e.TokenIsElevated;
    CloseHandle(tok);
    return r;
}

// Ouvre via le bureau de l'Explorateur (IShellDispatch2::ShellExecute) : le programme démarre avec les
// droits de l'Explorateur (utilisateur standard), même si LiteStart tourne en administrateur.
static bool ShellExecuteViaExplorer(const std::wstring& file, const wchar_t* params) {
    static const CLSID kShellWindows = {0x9BA05972, 0xF6A8, 0x11CF, {0xA4, 0x42, 0x00, 0xA0, 0xC9, 0x0A, 0x8F, 0x39}};
    static const GUID kTopLevelBrowser = {0x4C96BE40, 0x915C, 0x11CF, {0x99, 0xD3, 0x00, 0xAA, 0x00, 0x4A, 0xE8, 0x37}};
    bool ok = false;
    IShellWindows* sw = nullptr; IDispatch* disp = nullptr; IServiceProvider* sp = nullptr; IShellBrowser* sb = nullptr;
    IShellView* sv = nullptr; IDispatch* bg = nullptr; IShellFolderViewDual* fv = nullptr; IDispatch* app = nullptr;
    IShellDispatch2* sd = nullptr;
    VARIANT loc; VariantInit(&loc); loc.vt = VT_I4; loc.lVal = CSIDL_DESKTOP;
    VARIANT none; VariantInit(&none);
    long hw = 0;
    if (SUCCEEDED(CoCreateInstance(kShellWindows, nullptr, CLSCTX_LOCAL_SERVER, IID_IShellWindows, (void**)&sw)) &&
        sw->FindWindowSW(&loc, &none, SWC_DESKTOP, &hw, SWFO_NEEDDISPATCH, &disp) == S_OK && disp &&
        SUCCEEDED(disp->QueryInterface(IID_IServiceProvider, (void**)&sp)) &&
        SUCCEEDED(sp->QueryService(kTopLevelBrowser, IID_IShellBrowser, (void**)&sb)) &&
        SUCCEEDED(sb->QueryActiveShellView(&sv)) &&
        SUCCEEDED(sv->GetItemObject(SVGIO_BACKGROUND, IID_IDispatch, (void**)&bg)) &&
        SUCCEEDED(bg->QueryInterface(IID_IShellFolderViewDual, (void**)&fv)) &&
        SUCCEEDED(fv->get_Application(&app)) &&
        SUCCEEDED(app->QueryInterface(IID_IShellDispatch2, (void**)&sd))) {
        BSTR f = SysAllocString(file.c_str());
        VARIANT a; VariantInit(&a);
        if (params && *params) { a.vt = VT_BSTR; a.bstrVal = SysAllocString(params); }
        VARIANT show; VariantInit(&show); show.vt = VT_I4; show.lVal = SW_SHOWNORMAL;
        ok = SUCCEEDED(sd->ShellExecute(f, a, none, none, show));
        VariantClear(&a); SysFreeString(f);
    }
    IUnknown* all[] = {sd, app, fv, bg, sv, sb, sp, disp, sw};
    for (IUnknown* u : all) if (u) u->Release();
    return ok;
}

static void ShellOpen(const std::wstring& file, const wchar_t* params = nullptr) {
    Hide();
    AllowSetForegroundWindow(ASFW_ANY);
    if (g_elevated) {
        if (ShellExecuteViaExplorer(file, params)) return;
        Log(L"Lancement via l'Explorateur impossible, lancement direct : %ls", file.c_str());
    }
    SHELLEXECUTEINFOW sei{sizeof(sei)};
    sei.fMask = SEE_MASK_NOASYNC;
    sei.lpFile = file.c_str();
    sei.lpParameters = params;
    sei.nShow = SW_SHOWNORMAL;
    if (!ShellExecuteExW(&sei)) Log(L"Lancement impossible : %ls (%lu)", file.c_str(), GetLastError());
}
static void LaunchApp(int i) { if (i >= 0 && i < (int)g_apps.size()) ShellOpen(L"shell:AppsFolder\\" + g_apps[i].id); }

static void UrlEncode(const std::wstring& s, std::wstring& out) {
    int n = WideCharToMultiByte(CP_UTF8, 0, s.c_str(), (int)s.size(), nullptr, 0, nullptr, nullptr);
    std::string u(n, '\0'); WideCharToMultiByte(CP_UTF8, 0, s.c_str(), (int)s.size(), &u[0], n, nullptr, nullptr);
    for (unsigned char c : u) {
        if (isalnum(c) || c == '-' || c == '_' || c == '.') out += (wchar_t)c;
        else { wchar_t b[4]; swprintf(b, 4, L"%%%02X", c); out += b; }
    }
}

static void ExecResult(int n) {
    if (n < 0 || n >= (int)g_results.size()) return;
    const Result& r = g_results[n];
    if (r.type == 0) LaunchApp(r.idx);
    else if (r.type == 1) ShellOpen(kSettings[r.idx].uri);
    else {
        wchar_t prof[MAX_PATH] = L"C:\\"; GetEnvironmentVariableW(L"USERPROFILE", prof, MAX_PATH);
        std::wstring uri = L"search-ms:query=";
        UrlEncode(g_query, uri);
        uri += L"&crumb=location:";
        UrlEncode(prof, uri);
        ShellOpen(uri);
    }
}

static bool EnablePrivilege(const wchar_t* name) {
    HANDLE tok;
    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_ADJUST_PRIVILEGES | TOKEN_QUERY, &tok)) return false;
    TOKEN_PRIVILEGES tp{1};
    LookupPrivilegeValueW(nullptr, name, &tp.Privileges[0].Luid);
    tp.Privileges[0].Attributes = SE_PRIVILEGE_ENABLED;
    BOOL ok = AdjustTokenPrivileges(tok, FALSE, &tp, 0, nullptr, nullptr) && GetLastError() == ERROR_SUCCESS;
    CloseHandle(tok);
    return ok;
}

static POINT ToScreen(float x, float y) {
    return POINT{g_winX + (int)std::lround((SH + x) * g_scale), g_winY + (int)std::lround((SH + y) * g_scale)};
}

static int PopupMenu(const std::vector<std::pair<int, std::wstring>>& items, POINT at, bool above) {
    HMENU m = CreatePopupMenu();
    for (auto& it : items) {
        if (it.first == 0) AppendMenuW(m, MF_SEPARATOR, 0, nullptr);
        else AppendMenuW(m, MF_STRING, it.first, it.second.c_str());
    }
    g_inMenu = true;
    int cmd = (int)TrackPopupMenuEx(m, TPM_RETURNCMD | TPM_RIGHTBUTTON | (above ? TPM_BOTTOMALIGN : TPM_TOPALIGN) | TPM_LEFTALIGN,
                                    at.x, at.y, g_hwnd, nullptr);
    g_inMenu = false;
    DestroyMenu(m);
    return cmd;
}

static void PowerMenu(D2D1_RECT_F r) {
    int c = PopupMenu({{1, L"Mettre en veille"}, {2, L"Arrêter"}, {3, L"Redémarrer"}}, ToScreen(r.left, r.top - 4), true);
    if (!c) return;
    Hide();
    EnablePrivilege(SE_SHUTDOWN_NAME);
    if (c == 1) SetSuspendState(FALSE, FALSE, FALSE);
    else if (c == 2) ExitWindowsEx(EWX_SHUTDOWN | EWX_POWEROFF, SHTDN_REASON_MAJOR_OTHER | SHTDN_REASON_FLAG_PLANNED);
    else if (c == 3) ExitWindowsEx(EWX_REBOOT, SHTDN_REASON_MAJOR_OTHER | SHTDN_REASON_FLAG_PLANNED);
}

static void UserMenu(D2D1_RECT_F r) {
    int c = PopupMenu({{1, L"Modifier les paramètres du compte"}, {0, L""}, {2, L"Verrouiller"}, {3, L"Se déconnecter"}},
                      ToScreen(r.left, r.top - 4), true);
    if (c == 1) ShellOpen(L"ms-settings:yourinfo");
    else if (c == 2) { Hide(); LockWorkStation(); }
    else if (c == 3) { Hide(); ExitWindowsEx(EWX_LOGOFF, 0); }
}

static void AppContextMenu(int appIdx, int pinPos) {
    if (appIdx < 0) return;
    POINT p; GetCursorPos(&p);
    std::wstring id = g_apps[appIdx].id;
    bool pinned = IsPinned(id);
    std::vector<std::pair<int, std::wstring>> items;
    items.push_back({1, L"Ouvrir"});
    items.push_back({0, L""});
    if (pinned) {
        if (pinPos > 0) items.push_back({3, L"Déplacer au début"});
        items.push_back({2, L"Désépingler de l'accueil"});
    } else items.push_back({2, L"Épingler à l'accueil"});
    int c = PopupMenu(items, p, false);
    if (c == 1) { LaunchApp(appIdx); return; }
    if (c == 2) {
        if (pinned) g_pins.erase(std::remove_if(g_pins.begin(), g_pins.end(), [&](const std::wstring& s) { return _wcsicmp(s.c_str(), id.c_str()) == 0; }), g_pins.end());
        else g_pins.push_back(id);
        SavePins();
    } else if (c == 3) {
        auto it = std::find_if(g_pins.begin(), g_pins.end(), [&](const std::wstring& s) { return _wcsicmp(s.c_str(), id.c_str()) == 0; });
        if (it != g_pins.end()) { std::wstring v = *it; g_pins.erase(it); g_pins.insert(g_pins.begin(), v); SavePins(); }
    }
    Redraw();
}

static const Hit* HitAt(float x, float y) {
    for (auto it = g_hits.rbegin(); it != g_hits.rend(); ++it)
        if (x >= it->r.left && x < it->r.right && y >= it->r.top && y < it->r.bottom) return &*it;
    return nullptr;
}

static void MenuCoords(LPARAM lp, float& x, float& y) {   // coordonnées client -> repère du menu
    x = GET_X_LPARAM(lp) / g_scale - SH;
    y = GET_Y_LPARAM(lp) / g_scale - SH;
}

static void Activate(const Hit& h) {
    std::vector<int> pins;
    switch (h.kind) {
    case H_ALLBTN: g_view = V_ALL; g_scroll = 0; Redraw(); break;
    case H_BACKBTN: g_view = V_HOME; Redraw(); break;
    case H_MOREBTN: ShellOpen(L"shell:recent"); break;
    case H_PIN: pins = VisiblePins(); if (h.idx < (int)pins.size()) LaunchApp(pins[h.idx]); break;
    case H_REC: if (h.idx < (int)g_recent.size()) ShellOpen(g_recent[h.idx].lnk); break;
    case H_APPROW: LaunchApp(h.idx); break;
    case H_RESULT: ExecResult(h.idx); break;
    case H_USER: UserMenu(h.r); break;
    case H_POWER: PowerMenu(h.r); break;
    case H_SETTINGS: ShellOpen(L"ms-settings:"); break;
    case H_EXPLORER: ShellOpen(L"explorer.exe"); break;
    case H_PAGEDOT: g_page = h.idx; Redraw(); break;
    }
}

static void SetQuery(const std::wstring& q) {
    g_query = q;
    g_sel = 0;
    if (g_query.empty()) { g_view = V_HOME; g_results.clear(); }
    else { g_view = V_SEARCH; BuildResults(); }
    Redraw();
}

static void Paste() {
    if (!OpenClipboard(g_hwnd)) return;
    if (HANDLE h = GetClipboardData(CF_UNICODETEXT)) {
        if (const wchar_t* p = (const wchar_t*)GlobalLock(h)) {
            std::wstring s(p);
            GlobalUnlock(h);
            for (auto& c : s) if (c < 32) c = L' ';
            SetQuery(g_query + s.substr(0, 120));
        }
    }
    CloseClipboard();
}

// ------------------------------------------------------------------------------------------------
// Touche Windows : un appui seul ouvre LiteStart au lieu du menu de Windows 10
// ------------------------------------------------------------------------------------------------
// Relâchement d'un appui seul : touche non attribuée 0xE8 puis relâchement de Windows, injectés dans cet ordre.
// Pour Windows, l'appui n'est plus « seul » : il n'ouvre ni son menu Démarrer ni la recherche.
// (Injecter 0xE8 dès l'appui ne marche pas : une touche injectée depuis le crochet est traitée avant l'appui
// en cours d'examen, Windows voit alors 0xE8 puis Windows seule. Vérifié en VM : son menu s'ouvrait.)
static void SendMasked(DWORD winVk) {
    INPUT in[3]{};
    for (auto& i : in) { i.type = INPUT_KEYBOARD; i.ki.dwExtraInfo = kMarker; }
    in[0].ki.wVk = 0xE8;
    in[1].ki.wVk = 0xE8; in[1].ki.dwFlags = KEYEVENTF_KEYUP;
    in[2].ki.wVk = (WORD)winVk; in[2].ki.dwFlags = KEYEVENTF_KEYUP | KEYEVENTF_EXTENDEDKEY;
    SendInput(3, in, sizeof(INPUT));
}

// L'appui sur Windows passe tel quel : les raccourcis (Win+D, Win+Q, Win+X, Win+Échap de la Loupe…) restent
// natifs, y compris pour les outils dont le crochet ignore les touches rejouées. Seul le relâchement d'un
// appui seul est retenu, remplacé par 0xE8 + relâchement (SendMasked), et LiteStart s'ouvre.
static LRESULT CALLBACK KeyHook(int code, WPARAM wp, LPARAM lp) {
    if (code == HC_ACTION) {
        auto* k = (KBDLLHOOKSTRUCT*)lp;
        bool ours = (k->flags & LLKHF_INJECTED) && k->dwExtraInfo == kMarker;
        if (!ours) {
            bool down = wp == WM_KEYDOWN || wp == WM_SYSKEYDOWN;
            if (k->vkCode == VK_LWIN || k->vkCode == VK_RWIN) {
                if (down) {
                    if (!g_winDown) { g_winDown = true; g_winSent = false; }
                } else if (g_winDown) {
                    g_winDown = false;
                    if (!g_winSent) {
                        DWORD late = GetTickCount() - k->time;
                        SendMasked(k->vkCode);
                        PostMessageW(g_hwnd, WM_APP_TOGGLE, 0, (LPARAM)(late & 0xFFFFFF));
                        return 1;
                    }
                }
            } else {
                if (down && g_winDown) g_winSent = true;     // raccourci Windows : tout reste natif
                if (k->vkCode == VK_ESCAPE) {
                    bool ctrl = (GetAsyncKeyState(VK_CONTROL) & 0x8000) != 0;
                    if (down && ctrl && !g_winDown && !(GetAsyncKeyState(VK_MENU) & 0x8000) && !(GetAsyncKeyState(VK_SHIFT) & 0x8000)) {
                        g_escSwallowed = true;
                        PostMessageW(g_hwnd, WM_APP_TOGGLE, 0, 0);
                        return 1;
                    }
                    if (!down && g_escSwallowed) { g_escSwallowed = false; return 1; }
                }
            }
        }
    }
    return CallNextHookEx(g_hook, code, wp, lp);
}

// Le chemin du crochet reste en mémoire vive : après un vidage de la mémoire de travail, le premier appui au
// démarrage (disque occupé) pourrait sinon attendre la relecture de ces pages et dépasser le délai de Windows
static void LockPages(const void* p, SIZE_T n) { VirtualLock(const_cast<void*>(p), n); }
static __attribute__((noinline)) void LockHookStack() {
    volatile char buf[24576];
    for (SIZE_T i = 0; i < sizeof buf; i += 4096) buf[i] = 0;
    LockPages((const void*)buf, sizeof buf);
}
static void LockHookPath() {
    LockPages(reinterpret_cast<const void*>(&KeyHook), 8192);
    LockPages(reinterpret_cast<const void*>(&SendMasked), 4096);
    LockPages(&g_winDown, 1); LockPages(&g_hook, 1); LockPages(&g_hwnd, 1);
    auto base = (const BYTE*)GetModuleHandleW(nullptr);
    auto nt = (const IMAGE_NT_HEADERS*)(base + ((const IMAGE_DOS_HEADER*)base)->e_lfanew);
    const auto& iat = nt->OptionalHeader.DataDirectory[IMAGE_DIRECTORY_ENTRY_IAT];
    if (iat.Size) LockPages(base + iat.VirtualAddress, iat.Size);
    LockHookStack();
}

// Fil dédié au crochet clavier : Windows retire sans prévenir un crochet qui a répondu trop lentement une fois ;
// il est donc reposé toutes les 15 s (touche Windows relâchée), ce qui ne coûte rien
static HANDLE g_hookReady;
static DWORD WINAPI HookThread(LPVOID) {
    SetThreadPriority(GetCurrentThread(), THREAD_PRIORITY_TIME_CRITICAL);
    MSG m;
    PeekMessageW(&m, nullptr, 0, 0, PM_NOREMOVE);   // crée la file de messages du fil
    LockHookPath();
    HMODULE self = GetModuleHandleW(nullptr);
    g_hook = SetWindowsHookExW(WH_KEYBOARD_LL, KeyHook, self, 0);
    DWORD err = GetLastError();
    SetEvent(g_hookReady);
    if (!g_hook) { Log(L"Crochet clavier impossible (%lu)", err); return 0; }
    SetTimer(nullptr, 0, 15000, nullptr);
    while (GetMessageW(&m, nullptr, 0, 0) > 0) {
        if (m.message == WM_TIMER && !g_winDown) {
            UnhookWindowsHookEx(g_hook);
            HHOOK h = SetWindowsHookExW(WH_KEYBOARD_LL, KeyHook, self, 0);
            if (h) g_hook = h;
        }
    }
    UnhookWindowsHookEx(g_hook);
    return 0;
}

// ------------------------------------------------------------------------------------------------
// Barres de titre et barre des tâches
// ------------------------------------------------------------------------------------------------
// Avec le style visuel de Windows 11 (aero11), Windows 10 peint toutes les barres de titre avec la couleur de
// colorisation, qu'il remplit avec la couleur d'accent à chaque ouverture de session. Comme sous Windows 11, les
// barres restent neutres (gris foncé en mode sombre, gris clair en mode clair), sauf si « Afficher la couleur
// d'accentuation sur les barres de titre » est coché. Réglage en mémoire de DWM seulement, rien d'autre ne change.
struct DwmColorParams { UINT color, afterglow, colorBalance, afterglowBalance, blurBalance, glassReflection, opaqueBlend; };
typedef HRESULT (WINAPI *DwmGetColorParams_t)(DwmColorParams*);
typedef HRESULT (WINAPI *DwmSetColorParams_t)(DwmColorParams*, UINT);
static const UINT kTitleDark = 0xFF202020, kTitleLight = 0xFFF3F3F3;
static UINT g_msgTaskbarCreated;

static DWORD RegDword(const wchar_t* key, const wchar_t* name, DWORD def) {
    DWORD v = 0, sz = sizeof(v);
    return RegGetValueW(HKEY_CURRENT_USER, key, name, RRF_RT_REG_DWORD, nullptr, &v, &sz) == ERROR_SUCCESS ? v : def;
}

static void FixTitleColors() {
    static HMODULE dwm = LoadLibraryExW(L"dwmapi.dll", nullptr, LOAD_LIBRARY_SEARCH_SYSTEM32);
    static auto get = dwm ? (DwmGetColorParams_t)(void*)GetProcAddress(dwm, MAKEINTRESOURCEA(127)) : nullptr;
    static auto set = dwm ? (DwmSetColorParams_t)(void*)GetProcAddress(dwm, MAKEINTRESOURCEA(131)) : nullptr;
    wchar_t style[MAX_PATH] = L"";
    if (!get || !set || FAILED(GetCurrentThemeName(style, MAX_PATH, nullptr, 0, nullptr, 0)) || !StrStrIW(style, L"aero11")) return;
    DwmColorParams p{};
    if (FAILED(get(&p))) return;
    DwmColorParams w = p;
    bool ours = (p.color == kTitleDark || p.color == kTitleLight) && p.colorBalance == 100;
    if (RegDword(L"Software\\Microsoft\\Windows\\DWM", L"ColorPrevalence", 0)) {
        if (!ours) return;   // couleur d'accent voulue et déjà en place
        DWORD abgr = RegDword(L"Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Accent", L"AccentColorMenu", 0xFFD77800);
        w.color = w.afterglow = 0xC4000000 | (abgr & 0xFF) << 16 | (abgr & 0xFF00) | (abgr >> 16 & 0xFF);
        w.colorBalance = 89; w.afterglowBalance = 10; w.blurBalance = 1;
    } else {
        bool light = RegDword(L"Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", L"AppsUseLightTheme", 1) != 0;
        w.color = w.afterglow = light ? kTitleLight : kTitleDark;
        w.colorBalance = 100; w.afterglowBalance = 0; w.blurBalance = 0;
        if (w.color == p.color && w.afterglow == p.afterglow && p.colorBalance == 100 && p.afterglowBalance == 0 && p.blurBalance == 0) return;
    }
    HRESULT hr = set(&w, 0);
    Log(L"%lu barres de titre : %08X -> %08X (%08lX)", GetTickCount(), p.color, w.color, (unsigned long)hr);
}

static ULONGLONG ProcessStart(DWORD pid) {
    ULONGLONG t = 0;
    if (HANDLE hp = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, FALSE, pid)) {
        FILETIME c, e, k, u;
        if (GetProcessTimes(hp, &c, &e, &k, &u)) t = (ULONGLONG)c.dwHighDateTime << 32 | c.dwLowDateTime;
        CloseHandle(hp);
    }
    return t;
}

// Explorateur relancé (plantage, mise à jour…) : TaskbarX, démarré avant lui, ne recentre plus la barre et le
// bouton Démarrer d'origine réapparaît. On le relance via sa tâche planifiée, donc sans droits administrateur.
static void RestartStaleTaskbarX() {
    DWORD shellPid = 0;
    if (HWND tray = FindWindowW(L"Shell_TrayWnd", nullptr)) GetWindowThreadProcessId(tray, &shellPid);
    ULONGLONG shellStart = shellPid ? ProcessStart(shellPid) : 0;
    if (!shellStart) return;
    int stale = 0;
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return;
    PROCESSENTRY32W pe{sizeof(pe)};
    for (BOOL ok = Process32FirstW(snap, &pe); ok; ok = Process32NextW(snap, &pe)) {
        if (_wcsicmp(pe.szExeFile, L"TaskbarX.exe")) continue;
        ULONGLONG t = ProcessStart(pe.th32ProcessID);
        if (!t || t >= shellStart) continue;   // lancé après l'Explorateur actuel : il fonctionne
        if (HANDLE hp = OpenProcess(PROCESS_TERMINATE | SYNCHRONIZE, FALSE, pe.th32ProcessID)) {
            TerminateProcess(hp, 0); WaitForSingleObject(hp, 3000); CloseHandle(hp); stale++;
        }
    }
    CloseHandle(snap);
    if (!stale) return;
    wchar_t sys[MAX_PATH]; GetSystemDirectoryW(sys, MAX_PATH);
    std::wstring cmd = L"\"" + std::wstring(sys) + L"\\schtasks.exe\" /run /tn \\Win10Lite\\TaskbarX";
    STARTUPINFOW si{sizeof(si)}; PROCESS_INFORMATION pi{};
    BOOL ok = CreateProcessW(nullptr, &cmd[0], nullptr, nullptr, FALSE, CREATE_NO_WINDOW, nullptr, nullptr, &si, &pi);
    if (ok) { CloseHandle(pi.hThread); CloseHandle(pi.hProcess); }
    Log(L"%lu Explorateur relancé : TaskbarX relancé (%ls)", GetTickCount(), ok ? L"ok" : L"échec");
}

// ------------------------------------------------------------------------------------------------
// Fenêtre
// ------------------------------------------------------------------------------------------------
static LRESULT CALLBACK WndProc(HWND h, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
    case WM_APP_TOGGLE:
        if (g_debug) Log(L"%lu bascule (%ls)", GetTickCount(), g_visible ? L"ouvert" : L"fermé");
        // Touche Windows traitée en retard : noté pour le diagnostic
        if ((lp & 0xFFFFFF) > 150)
            Log(L"%lu touche Windows : %lu ms de retard", GetTickCount(), (unsigned long)(lp & 0xFFFFFF));
        Toggle(wp == 2);
        return 0;
    case WM_APP_SHOW: Show(); return 0;
    case WM_APP_HIDE: Hide(); return 0;
    case WM_APP_RETAKE:
        if (g_visible && GetForegroundWindow() != h) {
            g_showing = true;
            ForceForeground(h);
            g_showing = false;
            if (GetForegroundWindow() == h) g_fgAtShow = h;
            DbgFg(L"après reprise", true);
        }
        return 0;
    case WM_APP_REFRESH:
        if (g_visible) { g_enumTick = 0; return 0; }   // refait à la fermeture
        EnumApps();
        if ((g_pins.empty() || g_defaultPins) && !LoadPins()) DefaultPins();
        SetTimer(h, TIMER_PRELOAD, 30, nullptr);
        return 0;
    case WM_TIMER:
        if (wp == TIMER_ANIM) {
            float t = (GetTickCount() - g_animStart) / 190.f;
            if (g_visible) Present(t);
            if (t >= 1.f) { KillTimer(h, TIMER_ANIM); g_animStart = 0; }
        } else if (wp == TIMER_WATCH) {
            HWND fg = GetForegroundWindow();
            if (g_visible && !g_inMenu && fg != h && fg != g_fgAtShow && !MaybeRetake(fg)) { DbgFg(L"fermeture (premier plan changé)", true); Hide(); }
        } else if (wp == TIMER_REFRESH) {
            // Applis installées ou enregistrées plus tard (1re session, Store) : liste à jour sans ralentir l'ouverture
            // (chaque minute les 10 premières minutes, puis tous les quarts d'heure)
            DWORD every = GetTickCount() - g_startTick < 600000 ? 60000 : 900000;
            if (!g_visible && GetTickCount() - g_enumTick > every) PostMessageW(h, WM_APP_REFRESH, 0, 0);
            FixTitleColors();
        } else if (wp == TIMER_TITLE) {
            // Ouverture de session : Windows remet la couleur d'accent un peu après le démarrage de LiteStart
            FixTitleColors();
            if (GetTickCount() - g_startTick > 180000) KillTimer(h, TIMER_TITLE);
        } else if (wp == TIMER_SHELL) {
            KillTimer(h, TIMER_SHELL);
            RestartStaleTaskbarX();
            FixTitleColors();
        } else if (wp == TIMER_PRELOAD) {
            if (g_visible) return 0;   // menu ouvert : les icônes affichées se chargent à la demande
            // Chargement progressif des icônes au démarrage : le premier appui sur Windows est instantané
            if (!EnsureTarget()) { KillTimer(h, TIMER_PRELOAD); return 0; }
            std::vector<int> pins = VisiblePins();
            int done = 0;
            for (int i : pins) if (!g_apps[i].iconTried) { AppIcon(g_apps[i]); if (++done >= 4) return 0; }
            while (g_preloadPos < g_apps.size() && done < 4) { AppIcon(g_apps[g_preloadPos++]); done++; }
            if (g_preloadPos >= g_apps.size()) { KillTimer(h, TIMER_PRELOAD); TrimMemory(); }
        }
        return 0;
    case WM_ACTIVATE:
        if (g_debug && g_visible) Log(L"%lu WM_ACTIVATE %u (autre fenêtre %p)", GetTickCount(), (unsigned)LOWORD(wp), (void*)lp);
        if (LOWORD(wp) == WA_INACTIVE && g_visible && !g_inMenu && !g_showing && !MaybeRetake(GetForegroundWindow())) {
            DbgFg(L"fermeture (désactivée)", true);
            Hide();
        }
        return 0;
    case WM_MOUSEMOVE: {
        if (!g_tracking) { TRACKMOUSEEVENT tme{sizeof(tme), TME_LEAVE, h, 0}; TrackMouseEvent(&tme); g_tracking = true; }
        float x, y; MenuCoords(lp, x, y);
        const Hit* ht = HitAt(x, y);
        int k = ht ? ht->kind : H_NONE, i = ht ? ht->idx : -1;
        if (k == H_SEARCHBOX) { k = H_NONE; i = -1; }
        if (k != g_hoverKind || i != g_hoverIdx) { g_hoverKind = k; g_hoverIdx = i; Redraw(); }
        return 0;
    }
    case WM_MOUSELEAVE:
        g_tracking = false;
        if (g_hoverKind != H_NONE) { g_hoverKind = H_NONE; g_hoverIdx = -1; Redraw(); }
        return 0;
    case WM_LBUTTONDOWN: case WM_RBUTTONDOWN: {
        float x, y; MenuCoords(lp, x, y);
        if (x < 0 || y < 0 || x > MW || y > MH) { Hide(); return 0; }   // clic dans l'ombre
        const Hit* ht = HitAt(x, y);
        g_downKind = ht ? ht->kind : H_NONE; g_downIdx = ht ? ht->idx : -1;
        Redraw();
        return 0;
    }
    case WM_LBUTTONUP: {
        float x, y; MenuCoords(lp, x, y);
        const Hit* ht = HitAt(x, y);
        int dk = g_downKind, di = g_downIdx;
        g_downKind = H_NONE; g_downIdx = -1;
        if (ht && ht->kind == dk && ht->idx == di) { Hit copy = *ht; Activate(copy); }
        else Redraw();
        return 0;
    }
    case WM_RBUTTONUP: {
        float x, y; MenuCoords(lp, x, y);
        const Hit* ht = HitAt(x, y);
        g_downKind = H_NONE; g_downIdx = -1;
        if (!ht) return 0;
        if (ht->kind == H_PIN) { std::vector<int> p = VisiblePins(); if (ht->idx < (int)p.size()) AppContextMenu(p[ht->idx], ht->idx); }
        else if (ht->kind == H_APPROW) AppContextMenu(ht->idx, -1);
        else if (ht->kind == H_RESULT && ht->idx < (int)g_results.size() && g_results[ht->idx].type == 0) AppContextMenu(g_results[ht->idx].idx, -1);
        return 0;
    }
    case WM_MOUSEWHEEL: {
        int d = GET_WHEEL_DELTA_WPARAM(wp);
        if (g_view == V_ALL) {
            g_scroll = std::max(0.f, std::min(g_scrollMax, g_scroll - d / 120.f * 80.f));
            Redraw();
        } else if (g_view == V_HOME) {
            int pages = std::max(1, (int)((VisiblePins().size() + COLS * ROWS - 1) / (COLS * ROWS)));
            int np = std::max(0, std::min(pages - 1, g_page + (d < 0 ? 1 : -1)));
            if (np != g_page) { g_page = np; Redraw(); }
        }
        return 0;
    }
    case WM_CHAR: {
        wchar_t c = (wchar_t)wp;
        if (c == 8) { if (!g_query.empty()) SetQuery(g_query.substr(0, g_query.size() - 1)); }
        else if (c == 127) SetQuery(L"");
        else if (c >= 32 && g_query.size() < 120) SetQuery(g_query + c);
        return 0;
    }
    case WM_KEYDOWN:
        switch (wp) {
        case VK_ESCAPE:   // comme Windows 11 : Échap referme le menu (retour à l'accueil depuis « Toutes les applications »)
            if (g_view == V_ALL) { g_view = V_HOME; Redraw(); }
            else HideRestore();
            return 0;
        case VK_RETURN:
            if (g_view == V_SEARCH) ExecResult(g_sel);
            return 0;
        case VK_DOWN: case VK_UP:
            if (g_view == V_SEARCH && !g_results.empty()) {
                g_sel = (g_sel + (wp == VK_DOWN ? 1 : (int)g_results.size() - 1)) % (int)g_results.size();
                Redraw();
            } else if (g_view == V_ALL) {
                g_scroll = std::max(0.f, std::min(g_scrollMax, g_scroll + (wp == VK_DOWN ? 40.f : -40.f)));
                Redraw();
            }
            return 0;
        case VK_NEXT: case VK_PRIOR:
            if (g_view == V_ALL) {
                g_scroll = std::max(0.f, std::min(g_scrollMax, g_scroll + (wp == VK_NEXT ? 1 : -1) * (LIST_B - LIST_T - 40)));
                Redraw();
            }
            return 0;
        case 'V':
            if (GetKeyState(VK_CONTROL) & 0x8000) Paste();
            return 0;
        }
        break;
    case WM_DWMCOLORIZATIONCOLORCHANGED:
        FixTitleColors();
        return 0;
    case WM_SETTINGCHANGE:
        if (lp && !lstrcmpiW((const wchar_t*)lp, L"ImmersiveColorSet")) FixTitleColors();
        break;
    case WM_DESTROY:
        PostQuitMessage(0);
        return 0;
    }
    if (msg == g_msgTaskbarCreated && g_msgTaskbarCreated) { SetTimer(h, TIMER_SHELL, 8000, nullptr); return 0; }
    return DefWindowProcW(h, msg, wp, lp);
}

static void InitDarkMenus() {
    HMODULE ux = LoadLibraryExW(L"uxtheme.dll", nullptr, LOAD_LIBRARY_SEARCH_SYSTEM32);
    if (!ux) return;
    typedef int (WINAPI *SetPreferredAppMode_t)(int);
    typedef void (WINAPI *FlushMenuThemes_t)();
    auto setMode = (SetPreferredAppMode_t)(void*)GetProcAddress(ux, MAKEINTRESOURCEA(135));
    auto flush = (FlushMenuThemes_t)(void*)GetProcAddress(ux, MAKEINTRESOURCEA(136));
    if (setMode) setMode(2);   // menus contextuels sombres (Windows 10 1903+)
    if (flush) flush();
}

int WINAPI wWinMain(HINSTANCE inst, HINSTANCE, LPWSTR cmd, int) {
    g_inst = inst;
    std::wstring args = cmd ? cmd : L"";
    for (auto& c : args) c = (wchar_t)towlower(c);
    UINT request = 0;
    if (args.find(L"-toggle") != std::wstring::npos || args.find(L"/toggle") != std::wstring::npos) request = WM_APP_TOGGLE;
    else if (args.find(L"-show") != std::wstring::npos) request = WM_APP_SHOW;
    else if (args.find(L"-hide") != std::wstring::npos) request = WM_APP_HIDE;
    else if (args.find(L"-quit") != std::wstring::npos) request = WM_CLOSE;
    bool autorun = args.find(L"-autorun") != std::wstring::npos;
    g_debug = args.find(L"-debug") != std::wstring::npos;

    HANDLE mtx = CreateMutexW(nullptr, TRUE, L"Local\\LiteStart.Instance");
    DWORD merr = GetLastError();   // ACCESS_DENIED : le mutex appartient à une instance lancée en administrateur
    if (merr == ERROR_ALREADY_EXISTS || (!mtx && merr == ERROR_ACCESS_DENIED)) {
        if (autorun) return 0;
        // Une instance tourne déjà : on lui transmet la demande
        for (int i = 0; i < 20; i++) {
            if (HWND w = FindWindowW(kClass, nullptr)) {
                DWORD pid = 0; GetWindowThreadProcessId(w, &pid);
                AllowSetForegroundWindow(pid);
                PostMessageW(w, request ? request : WM_APP_TOGGLE, 2, 0);
                break;
            }
            Sleep(100);
        }
        return 0;
    }
    if (request == WM_CLOSE || request == WM_APP_HIDE) return 0;
    DeleteFileW(LogPath().c_str());

    CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE);
    if (FAILED(D2D1CreateFactory(D2D1_FACTORY_TYPE_SINGLE_THREADED, &g_d2d)) ||
        FAILED(DWriteCreateFactory(DWRITE_FACTORY_TYPE_SHARED, __uuidof(IDWriteFactory), (IUnknown**)&g_dw))) {
        Log(L"Direct2D/DirectWrite indisponible");
        return 1;
    }
    CoCreateInstance(CLSID_WICImagingFactory, nullptr, CLSCTX_INPROC_SERVER, IID_IWICImagingFactory, (void**)&g_wic);
    CreateFormats();
    InitDarkMenus();
    HDC sdc = GetDC(nullptr); g_memdc = CreateCompatibleDC(sdc); ReleaseDC(nullptr, sdc);

    WNDCLASSEXW wc{sizeof(wc)};
    wc.lpfnWndProc = WndProc; wc.hInstance = inst; wc.lpszClassName = kClass;
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.hIcon = LoadIconW(inst, MAKEINTRESOURCEW(1));
    RegisterClassExW(&wc);
    g_hwnd = CreateWindowExW(WS_EX_LAYERED | WS_EX_TOOLWINDOW | WS_EX_TOPMOST, kClass, L"Démarrer", WS_POPUP,
                             0, 0, 1, 1, nullptr, nullptr, inst, nullptr);
    if (!g_hwnd) return 1;
    g_elevated = IsElevated();
    // Les demandes du bouton Démarrer (processus non administrateur) doivent passer l'isolation UIPI
    // (de même pour les annonces de l'Explorateur et du système : barre des tâches recréée, couleurs changées)
    g_msgTaskbarCreated = RegisterWindowMessageW(L"TaskbarCreated");
    for (UINT m : {(UINT)WM_APP_TOGGLE, (UINT)WM_APP_SHOW, (UINT)WM_APP_HIDE, (UINT)WM_APP_REFRESH, (UINT)WM_CLOSE,
                   g_msgTaskbarCreated, (UINT)WM_SETTINGCHANGE, (UINT)WM_DWMCOLORIZATIONCOLORCHANGED})
        ChangeWindowMessageFilterEx(g_hwnd, m, MSGFLT_ALLOW, nullptr);

    g_hookReady = CreateEventW(nullptr, TRUE, FALSE, nullptr);
    DWORD hookTid = 0;
    HANDLE hookThread = CreateThread(nullptr, 0, HookThread, nullptr, 0, &hookTid);
    if (hookThread) WaitForSingleObject(g_hookReady, 5000);
    LoadUser();
    EnumApps();
    if (!LoadPins()) DefaultPins();
    // Échelle de l'écran principal pour précharger les icônes
    HMONITOR mon = MonitorFromPoint(POINT{0, 0}, MONITOR_DEFAULTTOPRIMARY);
    UINT dx = 96, dy = 96;
    if (SUCCEEDED(GetDpiForMonitor(mon, MDT_EFFECTIVE_DPI, &dx, &dy))) g_scale = dx / 96.f;
    SetTimer(g_hwnd, TIMER_PRELOAD, 30, nullptr);
    g_startTick = GetTickCount();
    SetTimer(g_hwnd, TIMER_REFRESH, 20000, nullptr);
    FixTitleColors();
    SetTimer(g_hwnd, TIMER_TITLE, 3000, nullptr);
    Log(L"LiteStart prêt : %u applications, %u épinglées, crochet %ls, mode %ls", (unsigned)g_apps.size(), (unsigned)VisiblePins().size(),
        g_hook ? L"actif" : L"absent", g_elevated ? L"administrateur" : L"standard");
    if (request) PostMessageW(g_hwnd, request, 0, 0);

    MSG m;
    while (GetMessageW(&m, nullptr, 0, 0) > 0) { TranslateMessage(&m); DispatchMessageW(&m); }
    if (hookThread) { PostThreadMessageW(hookTid, WM_QUIT, 0, 0); WaitForSingleObject(hookThread, 2000); }
    ReleaseMutex(mtx);
    CoUninitialize();
    return 0;
}
