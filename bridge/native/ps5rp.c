// ps5rp — petit programme C qui pilote la PS5 via la librairie de chiaki-ng.
//
// Pourquoi un binaire séparé : chiaki-ng est la référence maintenue du protocole
// Remote Play (Takion, FEC, chiffrement, gâchettes analogiques, vibrations) ;
// l'isoler dans un processus garde la passerelle Python simple et un crash côté
// protocole ne fait pas tomber le serveur web.
//
// Sous-commandes (les secrets passent par variables d'environnement, jamais par
// la ligne de commande, pour ne pas apparaître dans `ps`) :
//   ps5rp discover                 -> JSON d'état de la console
//   ps5rp wakeup                   -> réveille la console (PS5_REGIST_KEY)
//   ps5rp register --pin 12345678  -> JSON avec PS5_REGIST_KEY / PS5_RP_KEY
//   ps5rp stream [--res 720|1080] [--fps 30|60] [--bitrate kbps]
//        -> protocole binaire sur stdin/stdout (voir PROTOCOLE ci-dessous)
//
// Variables : PS5_HOST, PS5_REGIST_KEY (hex), PS5_RP_KEY (hex), PSN_ACCOUNT_ID (base64).
//
// PROTOCOLE (stdout, ps5rp -> passerelle), petit-boutiste :
//   u8 type | u32 longueur | u64 horodatage_us (CLOCK_MONOTONIC) | charge utile
//   'V' vidéo : i32 frames_perdues | u8 récupérée | Annex-B H.264 brut
//   'H' entête audio : u8 canaux | u8 bits | u32 fréquence | u32 taille_trame
//   'A' trame Opus brute
//   'E' événement JSON
// PROTOCOLE (stdin, passerelle -> ps5rp) : u8 type | u16 longueur | charge utile
//   'C' état manette (20 octets, voir apply_controller)
//   'I' demande d'image clé (IDR)
//   'B' mise en veille de la console
//   'P' code PIN de connexion (ASCII)
//   'S' arrêt propre

#define _GNU_SOURCE
#include <chiaki/base64.h>
#include <chiaki/common.h>
#include <chiaki/controller.h>
#include <chiaki/discovery.h>
#include <chiaki/log.h>
#include <chiaki/regist.h>
#include <chiaki/session.h>

#include <arpa/inet.h>
#include <errno.h>
#include <netdb.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

// ---------------------------------------------------------------------------
// Utilitaires
// ---------------------------------------------------------------------------

static pthread_mutex_t out_mutex = PTHREAD_MUTEX_INITIALIZER;
static int log_verbose = 0;

static uint64_t now_us(void)
{
	struct timespec ts;
	clock_gettime(CLOCK_MONOTONIC, &ts);
	return (uint64_t)ts.tv_sec * 1000000ULL + (uint64_t)ts.tv_nsec / 1000ULL;
}

static void die(const char *fmt, ...)
{
	va_list ap;
	va_start(ap, fmt);
	fprintf(stderr, "[ps5rp] ERREUR : ");
	vfprintf(stderr, fmt, ap);
	fprintf(stderr, "\n");
	va_end(ap);
	exit(2);
}

static const char *env_required(const char *name)
{
	const char *v = getenv(name);
	if(!v || !*v)
		die("variable d'environnement %s manquante", name);
	return v;
}

static int hex_nibble(char c)
{
	if(c >= '0' && c <= '9') return c - '0';
	if(c >= 'a' && c <= 'f') return c - 'a' + 10;
	if(c >= 'A' && c <= 'F') return c - 'A' + 10;
	return -1;
}

// Décode une chaîne hexadécimale dans out (taille max out_size). Retourne le nombre d'octets.
static size_t hex_decode(const char *hex, uint8_t *out, size_t out_size)
{
	size_t len = strlen(hex);
	if(len % 2 != 0)
		die("valeur hexadécimale de longueur impaire");
	if(len / 2 > out_size)
		die("valeur hexadécimale trop longue (%zu octets max)", out_size);
	for(size_t i = 0; i < len / 2; i++)
	{
		int hi = hex_nibble(hex[2 * i]), lo = hex_nibble(hex[2 * i + 1]);
		if(hi < 0 || lo < 0)
			die("caractère non hexadécimal");
		out[i] = (uint8_t)((hi << 4) | lo);
	}
	return len / 2;
}

static void hex_encode(const uint8_t *in, size_t n, char *out)
{
	static const char *digits = "0123456789abcdef";
	for(size_t i = 0; i < n; i++)
	{
		out[2 * i] = digits[in[i] >> 4];
		out[2 * i + 1] = digits[in[i] & 0xf];
	}
	out[2 * n] = '\0';
}

// Échappe une chaîne pour JSON (ASCII simple, suffisant pour noms/raisons).
static void json_str(FILE *f, const char *s)
{
	fputc('"', f);
	for(; s && *s; s++)
	{
		unsigned char c = (unsigned char)*s;
		if(c == '"' || c == '\\') { fputc('\\', f); fputc(c, f); }
		else if(c < 0x20) fprintf(f, "\\u%04x", c);
		else fputc(c, f);
	}
	fputc('"', f);
}

static void log_cb(ChiakiLogLevel level, const char *msg, void *user)
{
	(void)user;
	if(level == CHIAKI_LOG_DEBUG || level == CHIAKI_LOG_VERBOSE)
	{
		if(!log_verbose)
			return;
	}
	fprintf(stderr, "[chiaki %c] %s\n", chiaki_log_level_char(level), msg);
}

static ChiakiLog chiaki_log_ctx;

static void init_lib(void)
{
	chiaki_log_init(&chiaki_log_ctx, CHIAKI_LOG_ALL, log_cb, NULL);
	ChiakiErrorCode err = chiaki_lib_init();
	if(err != CHIAKI_ERR_SUCCESS)
		die("chiaki_lib_init : %s", chiaki_error_string(err));
}

// Écrit une trame complète sur stdout de façon atomique (plusieurs threads écrivent).
static void emit(char type, const void *a, size_t a_len, const void *b, size_t b_len)
{
	uint8_t hdr[13];
	uint32_t len = (uint32_t)(a_len + b_len);
	uint64_t ts = now_us();
	hdr[0] = (uint8_t)type;
	memcpy(hdr + 1, &len, 4);   // x86/ARM : petit-boutiste
	memcpy(hdr + 5, &ts, 8);
	pthread_mutex_lock(&out_mutex);
	fwrite(hdr, 1, sizeof(hdr), stdout);
	if(a_len) fwrite(a, 1, a_len, stdout);
	if(b_len) fwrite(b, 1, b_len, stdout);
	fflush(stdout);
	pthread_mutex_unlock(&out_mutex);
}

static void emit_event_json(const char *fmt, ...)
{
	char buf[1024];
	va_list ap;
	va_start(ap, fmt);
	int n = vsnprintf(buf, sizeof(buf), fmt, ap);
	va_end(ap);
	if(n < 0) return;
	if((size_t)n >= sizeof(buf)) n = sizeof(buf) - 1;
	emit('E', buf, (size_t)n, NULL, 0);
}

// Résout PS5_HOST en sockaddr IPv4/IPv6 pour la découverte UDP.
static struct sockaddr *resolve_udp(const char *host, socklen_t *len_out)
{
	struct addrinfo hints, *res = NULL;
	memset(&hints, 0, sizeof(hints));
	hints.ai_socktype = SOCK_DGRAM;
	hints.ai_family = strchr(host, ':') ? AF_INET6 : AF_INET;
	if(getaddrinfo(host, NULL, &hints, &res) != 0 || !res)
		die("impossible de résoudre l'hôte %s", host);
	struct sockaddr *addr = malloc(res->ai_addrlen);
	memcpy(addr, res->ai_addr, res->ai_addrlen);
	*len_out = res->ai_addrlen;
	freeaddrinfo(res);
	return addr;
}

// ---------------------------------------------------------------------------
// discover
// ---------------------------------------------------------------------------

static int discover_found = 0;

static void discovery_cb(ChiakiDiscoveryHost *host, void *user)
{
	(void)user;
	discover_found = 1;
	FILE *f = stdout;
	fprintf(f, "{\"state\":");
	json_str(f, chiaki_discovery_host_state_string(host->state));
	fprintf(f, ",\"ps5\":%s", chiaki_discovery_host_is_ps5(host) ? "true" : "false");
#define FIELD(name) if(host->name) { fprintf(f, ",\"" #name "\":"); json_str(f, host->name); }
	CHIAKI_DISCOVERY_HOST_STRING_FOREACH(FIELD)
#undef FIELD
	fprintf(f, "}\n");
	fflush(f);
}

static int cmd_discover(int argc, char **argv)
{
	double timeout = 2.0;
	for(int i = 0; i < argc; i++)
		if(!strcmp(argv[i], "--timeout") && i + 1 < argc) timeout = atof(argv[++i]);

	const char *host = env_required("PS5_HOST");
	socklen_t addr_len;
	struct sockaddr *addr = resolve_udp(host, &addr_len);
	if(addr->sa_family == AF_INET)
		((struct sockaddr_in *)addr)->sin_port = htons(CHIAKI_DISCOVERY_PORT_PS5);
	else
		((struct sockaddr_in6 *)addr)->sin6_port = htons(CHIAKI_DISCOVERY_PORT_PS5);

	ChiakiDiscovery discovery;
	if(chiaki_discovery_init(&discovery, &chiaki_log_ctx, addr->sa_family) != CHIAKI_ERR_SUCCESS)
		die("initialisation de la découverte impossible");
	ChiakiDiscoveryThread thread;
	if(chiaki_discovery_thread_start_oneshot(&thread, &discovery, discovery_cb, NULL) != CHIAKI_ERR_SUCCESS)
		die("thread de découverte impossible");

	ChiakiDiscoveryPacket packet;
	memset(&packet, 0, sizeof(packet));
	packet.cmd = CHIAKI_DISCOVERY_CMD_SRCH;
	packet.protocol_version = CHIAKI_DISCOVERY_PROTOCOL_VERSION_PS5;
	chiaki_discovery_send(&discovery, &packet, addr, addr_len);

	ChiakiErrorCode err = chiaki_thread_timedjoin(&thread.thread, NULL, (uint64_t)(timeout * 1000));
	if(err == CHIAKI_ERR_TIMEOUT)
		chiaki_discovery_thread_stop(&thread);
	chiaki_discovery_fini(&discovery);
	free(addr);
	if(!discover_found)
	{
		printf("{\"state\":\"unreachable\"}\n");
		return 1;
	}
	return 0;
}

// ---------------------------------------------------------------------------
// wakeup
// ---------------------------------------------------------------------------

// PS5_REGIST_KEY est le champ rp_regist_key (16 octets) encodé en hex. Il contient
// lui-même une chaîne ASCII hexadécimale (ex. "9f3eed93") : c'est elle qui sert
// d'identifiant de réveil, comme dans chiaki-ng.
static void load_regist_key(char out[CHIAKI_SESSION_AUTH_SIZE])
{
	memset(out, 0, CHIAKI_SESSION_AUTH_SIZE);
	hex_decode(env_required("PS5_REGIST_KEY"), (uint8_t *)out, CHIAKI_SESSION_AUTH_SIZE);
}

static int cmd_wakeup(void)
{
	const char *host = env_required("PS5_HOST");
	char regist_key[CHIAKI_SESSION_AUTH_SIZE + 1];
	load_regist_key(regist_key);
	regist_key[CHIAKI_SESSION_AUTH_SIZE] = '\0';
	uint64_t credential = (uint64_t)strtoull(regist_key, NULL, 16);
	ChiakiErrorCode err = chiaki_discovery_wakeup(&chiaki_log_ctx, NULL, host, credential, true);
	if(err != CHIAKI_ERR_SUCCESS)
	{
		printf("{\"ok\":false,\"error\":");
		json_str(stdout, chiaki_error_string(err));
		printf("}\n");
		return 1;
	}
	printf("{\"ok\":true}\n");
	return 0;
}

// ---------------------------------------------------------------------------
// register
// ---------------------------------------------------------------------------

static pthread_mutex_t regist_mutex = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t regist_cond = PTHREAD_COND_INITIALIZER;
static int regist_done = 0;
static int regist_ok = 0;
static ChiakiRegisteredHost regist_result;

static void regist_cb(ChiakiRegistEvent *event, void *user)
{
	(void)user;
	pthread_mutex_lock(&regist_mutex);
	if(event->type == CHIAKI_REGIST_EVENT_TYPE_FINISHED_SUCCESS && event->registered_host)
	{
		regist_result = *event->registered_host;
		regist_ok = 1;
	}
	regist_done = 1;
	pthread_cond_signal(&regist_cond);
	pthread_mutex_unlock(&regist_mutex);
}

static void load_psn_account_id(uint8_t out[CHIAKI_PSN_ACCOUNT_ID_SIZE])
{
	const char *b64 = env_required("PSN_ACCOUNT_ID");
	size_t out_size = CHIAKI_PSN_ACCOUNT_ID_SIZE;
	uint8_t buf[64];
	out_size = sizeof(buf);
	if(chiaki_base64_decode(b64, strlen(b64), buf, &out_size) != CHIAKI_ERR_SUCCESS
		|| out_size != CHIAKI_PSN_ACCOUNT_ID_SIZE)
		die("PSN_ACCOUNT_ID invalide : il faut %d octets encodés en base64", CHIAKI_PSN_ACCOUNT_ID_SIZE);
	memcpy(out, buf, CHIAKI_PSN_ACCOUNT_ID_SIZE);
}

static int cmd_register(int argc, char **argv)
{
	const char *pin_str = NULL;
	for(int i = 0; i < argc; i++)
		if(!strcmp(argv[i], "--pin") && i + 1 < argc) pin_str = argv[++i];
	if(!pin_str || strlen(pin_str) != 8)
		die("--pin attendu : les 8 chiffres affichés par la PS5 (Paramètres > Système > Lecture à distance > Lier un appareil)");

	ChiakiRegistInfo info;
	memset(&info, 0, sizeof(info));
	info.target = CHIAKI_TARGET_PS5_1;
	info.host = env_required("PS5_HOST");
	info.broadcast = false;
	info.psn_online_id = NULL;
	load_psn_account_id(info.psn_account_id);
	info.pin = (uint32_t)strtoul(pin_str, NULL, 10);
	info.console_pin = 0;
	info.holepunch_info = NULL;
	info.rudp = NULL;

	ChiakiRegist regist;
	ChiakiErrorCode err = chiaki_regist_start(&regist, &chiaki_log_ctx, &info, regist_cb, NULL);
	if(err != CHIAKI_ERR_SUCCESS)
		die("démarrage de l'enregistrement impossible : %s", chiaki_error_string(err));

	struct timespec deadline;
	clock_gettime(CLOCK_REALTIME, &deadline);
	deadline.tv_sec += 30;
	pthread_mutex_lock(&regist_mutex);
	while(!regist_done)
	{
		if(pthread_cond_timedwait(&regist_cond, &regist_mutex, &deadline) == ETIMEDOUT)
			break;
	}
	int ok = regist_ok;
	pthread_mutex_unlock(&regist_mutex);
	chiaki_regist_stop(&regist);
	chiaki_regist_fini(&regist);

	if(!ok)
	{
		printf("{\"ok\":false,\"error\":\"enregistrement refusé ou délai dépassé (PIN expiré ? PSN_ACCOUNT_ID faux ?)\"}\n");
		return 1;
	}
	char regist_hex[2 * CHIAKI_SESSION_AUTH_SIZE + 1], rp_key_hex[2 * 0x10 + 1], mac_hex[13];
	hex_encode((const uint8_t *)regist_result.rp_regist_key, CHIAKI_SESSION_AUTH_SIZE, regist_hex);
	hex_encode(regist_result.rp_key, 0x10, rp_key_hex);
	hex_encode(regist_result.server_mac, 6, mac_hex);
	char nickname[sizeof(regist_result.server_nickname) + 1];
	memcpy(nickname, regist_result.server_nickname, sizeof(regist_result.server_nickname));
	nickname[sizeof(regist_result.server_nickname)] = '\0';
	printf("{\"ok\":true,\"regist_key\":\"%s\",\"rp_key\":\"%s\",\"mac\":\"%s\",\"nickname\":", regist_hex, rp_key_hex, mac_hex);
	json_str(stdout, nickname);
	printf("}\n");
	return 0;
}

// ---------------------------------------------------------------------------
// stream
// ---------------------------------------------------------------------------

static ChiakiSession session;
static ChiakiControllerState ctrl_state;
static int touch_id = -1;
static pthread_mutex_t quit_mutex = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t quit_cond = PTHREAD_COND_INITIALIZER;
static int quit_flag = 0;

static void signal_quit(void)
{
	pthread_mutex_lock(&quit_mutex);
	quit_flag = 1;
	pthread_cond_broadcast(&quit_cond);
	pthread_mutex_unlock(&quit_mutex);
}

static bool video_cb(uint8_t *buf, size_t buf_size, int32_t frames_lost, bool frame_recovered, void *user)
{
	(void)user;
	uint8_t meta[5];
	memcpy(meta, &frames_lost, 4);
	meta[4] = frame_recovered ? 1 : 0;
	emit('V', meta, sizeof(meta), buf, buf_size);
	return true;
}

static void audio_header_cb(ChiakiAudioHeader *header, void *user)
{
	(void)user;
	uint8_t p[10];
	p[0] = header->channels;
	p[1] = header->bits;
	memcpy(p + 2, &header->rate, 4);
	memcpy(p + 6, &header->frame_size, 4);
	emit('H', p, sizeof(p), NULL, 0);
}

static void audio_frame_cb(uint8_t *buf, size_t buf_size, void *user)
{
	(void)user;
	emit('A', buf, buf_size, NULL, 0);
}

static void event_cb(ChiakiEvent *event, void *user)
{
	(void)user;
	switch(event->type)
	{
		case CHIAKI_EVENT_CONNECTED:
			emit_event_json("{\"type\":\"connected\"}");
			break;
		case CHIAKI_EVENT_LOGIN_PIN_REQUEST:
			emit_event_json("{\"type\":\"login_pin_request\",\"incorrect\":%s}",
				event->login_pin_request.pin_incorrect ? "true" : "false");
			break;
		case CHIAKI_EVENT_RUMBLE:
			emit_event_json("{\"type\":\"rumble\",\"left\":%u,\"right\":%u}",
				(unsigned)event->rumble.left, (unsigned)event->rumble.right);
			break;
		case CHIAKI_EVENT_NICKNAME_RECEIVED:
		{
			char nick[0x21];
			memcpy(nick, event->server_nickname, 0x20);
			nick[0x20] = '\0';
			for(char *c = nick; *c; c++) if(*c == '"' || *c == '\\' || (unsigned char)*c < 0x20) *c = '_';
			emit_event_json("{\"type\":\"nickname\",\"nickname\":\"%s\"}", nick);
			break;
		}
		case CHIAKI_EVENT_VIDEO_FEC_FAILURE:
			emit_event_json("{\"type\":\"fec_failure\",\"frame\":%d,\"idr_requested\":%s}",
				(int)event->video_fec_failure.frame_index,
				event->video_fec_failure.idr_request_sent ? "true" : "false");
			break;
		case CHIAKI_EVENT_QUIT:
		{
			char reason[512];
			snprintf(reason, sizeof(reason), "%s", event->quit.reason_str ? event->quit.reason_str : "");
			for(char *c = reason; *c; c++) if(*c == '"' || *c == '\\' || (unsigned char)*c < 0x20) *c = '_';
			emit_event_json("{\"type\":\"quit\",\"reason\":\"%s\",\"error\":%s,\"detail\":\"%s\"}",
				chiaki_quit_reason_string(event->quit.reason),
				chiaki_quit_reason_is_error(event->quit.reason) ? "true" : "false",
				reason);
			signal_quit();
			break;
		}
		default:
			break;
	}
}

static int16_t rd_i16(const uint8_t *p) { int16_t v; memcpy(&v, p, 2); return v; }
static uint16_t rd_u16(const uint8_t *p) { uint16_t v; memcpy(&v, p, 2); return v; }

// Charge utile 'C' (20 octets) :
//  u32 boutons (masque ChiakiControllerButton) | u8 L2 | u8 R2 |
//  i16 LX | i16 LY | i16 RX | i16 RY | u8 doigt_posé | u8 réservé | u16 X | u16 Y (pavé tactile)
static void apply_controller(const uint8_t *p, size_t len)
{
	if(len < 20)
		return;
	uint32_t buttons;
	memcpy(&buttons, p, 4);
	ctrl_state.buttons = buttons & 0xffff;
	ctrl_state.l2_state = p[4];
	ctrl_state.r2_state = p[5];
	ctrl_state.left_x = rd_i16(p + 6);
	ctrl_state.left_y = rd_i16(p + 8);
	ctrl_state.right_x = rd_i16(p + 10);
	ctrl_state.right_y = rd_i16(p + 12);
	bool touching = p[14] != 0;
	uint16_t tx = rd_u16(p + 16), ty = rd_u16(p + 18);
	if(touching)
	{
		if(touch_id < 0)
			touch_id = chiaki_controller_state_start_touch(&ctrl_state, tx, ty);
		else
			chiaki_controller_state_set_touch_pos(&ctrl_state, (uint8_t)touch_id, tx, ty);
	}
	else if(touch_id >= 0)
	{
		chiaki_controller_state_stop_touch(&ctrl_state, (uint8_t)touch_id);
		touch_id = -1;
	}
	chiaki_session_set_controller_state(&session, &ctrl_state);
}

static int read_full(int fd, void *buf, size_t n)
{
	uint8_t *p = buf;
	while(n > 0)
	{
		ssize_t r = read(fd, p, n);
		if(r == 0) return 0;
		if(r < 0) { if(errno == EINTR) continue; return -1; }
		p += r;
		n -= (size_t)r;
	}
	return 1;
}

static void *stdin_thread(void *arg)
{
	(void)arg;
	uint8_t hdr[3];
	uint8_t payload[65536];
	for(;;)
	{
		if(read_full(STDIN_FILENO, hdr, 3) <= 0)
			break;
		uint16_t len;
		memcpy(&len, hdr + 1, 2);
		if(len && read_full(STDIN_FILENO, payload, len) <= 0)
			break;
		switch(hdr[0])
		{
			case 'C': apply_controller(payload, len); break;
			case 'I': chiaki_session_request_idr(&session); break;
			case 'B': chiaki_session_goto_bed(&session); break;
			case 'P': chiaki_session_set_login_pin(&session, payload, len); break;
			case 'S': goto end;
			default: break;
		}
	}
end:
	// Fin de stdin = la passerelle a fermé la session.
	signal_quit();
	return NULL;
}

static int cmd_stream(int argc, char **argv)
{
	int res = 720, fps = 60, bitrate = 0;
	for(int i = 0; i < argc; i++)
	{
		if(!strcmp(argv[i], "--res") && i + 1 < argc) res = atoi(argv[++i]);
		else if(!strcmp(argv[i], "--fps") && i + 1 < argc) fps = atoi(argv[++i]);
		else if(!strcmp(argv[i], "--bitrate") && i + 1 < argc) bitrate = atoi(argv[++i]);
	}

	ChiakiConnectInfo info;
	memset(&info, 0, sizeof(info));
	info.ps5 = true;
	info.host = env_required("PS5_HOST");
	load_regist_key(info.regist_key);
	uint8_t morning[0x10] = {0};
	if(hex_decode(env_required("PS5_RP_KEY"), morning, sizeof(morning)) != sizeof(morning))
		die("PS5_RP_KEY doit faire 16 octets (32 caractères hex)");
	memcpy(info.morning, morning, sizeof(morning));
	if(getenv("PSN_ACCOUNT_ID") && *getenv("PSN_ACCOUNT_ID"))
		load_psn_account_id(info.psn_account_id);

	chiaki_connect_video_profile_preset(&info.video_profile,
		res >= 1080 ? CHIAKI_VIDEO_RESOLUTION_PRESET_1080p : CHIAKI_VIDEO_RESOLUTION_PRESET_720p,
		fps >= 60 ? CHIAKI_VIDEO_FPS_PRESET_60 : CHIAKI_VIDEO_FPS_PRESET_30);
	if(bitrate > 0)
		info.video_profile.bitrate = (unsigned int)bitrate;
	// H.264 : seul codec décodé matériellement en WebRTC par Chrome Android ET Safari iOS.
	info.video_profile.codec = CHIAKI_CODEC_H264;
	info.video_profile_auto_downgrade = true;
	info.enable_keyboard = false;
	// DualSense désactivé : la PS5 envoie alors des événements de vibration classiques
	// (2 moteurs) que le navigateur sait jouer, au lieu de l'audio haptique.
	info.enable_dualsense = false;
	info.audio_video_disabled = CHIAKI_NONE_DISABLED;
	info.auto_regist = false;
	info.holepunch_session = NULL;
	info.rudp_sock = NULL;
	info.packet_loss_max = 0.05;
	info.enable_idr_on_fec_failure = true;

	ChiakiErrorCode err = chiaki_session_init(&session, &info, &chiaki_log_ctx);
	if(err != CHIAKI_ERR_SUCCESS)
		die("chiaki_session_init : %s", chiaki_error_string(err));

	chiaki_session_set_event_cb(&session, event_cb, NULL);
	chiaki_session_set_video_sample_cb(&session, video_cb, NULL);
	ChiakiAudioSink sink;
	sink.user = NULL;
	sink.header_cb = audio_header_cb;
	sink.frame_cb = audio_frame_cb;
	chiaki_session_set_audio_sink(&session, &sink);

	chiaki_controller_state_set_idle(&ctrl_state);

	err = chiaki_session_start(&session);
	if(err != CHIAKI_ERR_SUCCESS)
	{
		chiaki_session_fini(&session);
		die("chiaki_session_start : %s", chiaki_error_string(err));
	}
	emit_event_json("{\"type\":\"starting\",\"width\":%u,\"height\":%u,\"fps\":%u,\"bitrate\":%u}",
		info.video_profile.width, info.video_profile.height, info.video_profile.max_fps, info.video_profile.bitrate);

	pthread_t reader;
	pthread_create(&reader, NULL, stdin_thread, NULL);
	pthread_detach(reader);

	pthread_mutex_lock(&quit_mutex);
	while(!quit_flag)
		pthread_cond_wait(&quit_cond, &quit_mutex);
	pthread_mutex_unlock(&quit_mutex);

	chiaki_session_stop(&session);
	chiaki_session_join(&session);
	chiaki_session_fini(&session);
	return 0;
}

int main(int argc, char **argv)
{
	if(argc < 2)
	{
		fprintf(stderr, "usage : ps5rp discover|wakeup|register --pin XXXXXXXX|stream [--res 720|1080] [--fps 30|60] [--bitrate kbps]\n");
		return 2;
	}
	if(getenv("PS5RP_VERBOSE"))
		log_verbose = 1;
	init_lib();
	const char *cmd = argv[1];
	if(!strcmp(cmd, "discover")) return cmd_discover(argc - 2, argv + 2);
	if(!strcmp(cmd, "wakeup")) return cmd_wakeup();
	if(!strcmp(cmd, "register")) return cmd_register(argc - 2, argv + 2);
	if(!strcmp(cmd, "stream")) return cmd_stream(argc - 2, argv + 2);
	fprintf(stderr, "commande inconnue : %s\n", cmd);
	return 2;
}
