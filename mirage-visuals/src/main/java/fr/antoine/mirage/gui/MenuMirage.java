package fr.antoine.mirage.gui;

import com.mojang.blaze3d.platform.InputConstants;
import fr.antoine.mirage.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/** Le menu : navigation à gauche, modules au centre, réglages à droite. Dessiné en unités virtuelles 640 × 380. */
public class MenuMirage extends Screen {
	private static final int L = 640, H = 380, GX = 0, GW = 142, MX = 150, MW = 210, DX = 368, DW = 272;
	private static final int TXT = 0xFFF3EEF2, GRIS = 0xFFA79FA8;

	/** actif/basculer valent null pour une page sans interrupteur. */
	private record Module(String id, String nom, String desc, BooleanSupplier actif, Runnable basculer) {}
	private static final List<Module> VISUELS = List.of(
		new Module("butin", "Faux butin", "Remplace des objets par d'autres", () -> Cfg.c.butin, () -> Cfg.c.butin ^= true),
		new Module("solde", "Faux solde", "Ton argent affiché par /bal", () -> Cfg.c.solde, () -> Cfg.c.solde ^= true),
		new Module("paiement", "Faux /pay", "Paiements simulés, taxe comprise", () -> Cfg.c.paiement, () -> Cfg.c.paiement ^= true),
		new Module("maj", "Solde des autres", "Choisis ce que /bal Joueur affiche", () -> Cfg.c.majSolde, () -> Cfg.c.majSolde ^= true),
		new Module("stats", "Fausses stats", "Tableau à droite et /stats", () -> Cfg.c.stats, () -> Cfg.c.stats ^= true),
		new Module("media", "Faux média", "Pseudo et grade : tab, chat, étiquette", () -> Cfg.c.media, () -> Cfg.c.media ^= true),
		new Module("skelly", "Faux spawners", "7 créatures, empilables, avec leur butin", () -> Cfg.c.skelly, () -> Cfg.c.skelly ^= true),
		new Module("elytre", "Vol elytra", "Plastron en cuivre = élytres", () -> Cfg.c.elytre, () -> Cfg.c.elytre ^= true),
		new Module("schema", "Fausse base", "Stashs, bases et schémas à visiter", () -> Cfg.c.schema, MenuMirage::basculerSchema),
		new Module("regear", "Auto regear", "Kit complet en un clic", () -> Cfg.c.regear, () -> Cfg.c.regear ^= true),
		new Module("retouche", "Retouche d'objet", "Nom, couleur, quantité, enchantements", null, null),
		new Module("commandes", "Commandes", "Faux /ah et faux /order", () -> Cfg.c.commandes, () -> Cfg.c.commandes ^= true),
		new Module("recettes", "Pluie de paiements", "Faux paiements et ventes reçus", () -> Cfg.c.recettes, () -> Cfg.c.recettes ^= true),
		new Module("tp", "Pluie de TP", "Fausses demandes de téléportation", () -> Cfg.c.tp, () -> Cfg.c.tp ^= true));
	private static final List<Module> CLIENT = List.of(
		new Module("reglages", "Réglages", "Affichage, sons, musique et touches", null, null),
		new Module("avatar", "Avatar", "Personnalise l'aperçu du personnage", null, null),
		new Module("theme", "Thème", "Change les couleurs du menu", null, null));

	private static void basculerSchema() {
		Cfg.c.schema ^= true;
		if (!Cfg.c.schema) Blocs.enleverSchema(Minecraft.getInstance().level);
	}

	// Mémorisés entre deux ouvertures
	private static boolean ongletClient, seulementActifs;
	private static String page = "butin", recherche = "";

	private record Zone(float x, float y, float w, float h, Runnable action) { boolean a(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; } }
	private final List<Zone> zones = new ArrayList<>();
	private float ech, ox, oy;
	private double mx, my;
	private int defilM, defilD, maxM, maxD, cy;
	private String focus, tampon = "", statut = "Enregistré.";
	private Consumer<String> valider;
	private DoubleConsumer glisse;
	private float glisseX, glisseW;
	private int clipY0 = -1, clipY1 = 9999;
	private final long ouvert = Util.getMillis();

	// Champs du module butin / retouche
	private String de = "", vers = "", prix = "", rNom = "", rNombre = "64";
	private boolean rBrille = true;

	public MenuMirage() { super(Component.literal("Mirage Visuals")); }

	/** Ouvre directement une page (utilisé par le bouton Personnaliser et les tests). */
	public static void allerA(String id) { page = id; rubrique = -1; ongletClient = CLIENT.stream().anyMatch(m -> m.id.equals(id)); }

	@Override public boolean isPauseScreen() { return false; }
	@Override public void removed() { quitterChamp(); Sons.couper(); Cfg.enregistrer(); }

	// ───────────────────────── Entrées ─────────────────────────

	private double vx(double x) { return (x - ox) / ech; }
	private double vy(double y) { return (y - oy) / ech; }

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		double x = vx(e.x()), y = vy(e.y());
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		List<Zone> l = List.copyOf(zones);
		for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).a(x, y)) {
			mx = x;
			l.get(i).action.run();
			return true;
		}
		quitterChamp();
		return true;
	}

	@Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (glisse == null) return false;
		glisse.accept(Math.clamp((vx(e.x()) - glisseX) / glisseW, 0, 1));
		return true;
	}

	@Override public boolean mouseReleased(MouseButtonEvent e) {
		if (glisse != null) { glisse = null; sauver(); }
		return super.mouseReleased(e);
	}

	@Override public boolean mouseScrolled(double x, double y, double h, double v) {
		if (vx(x) >= DX) defilD = (int) Math.clamp(defilD - v * 18, 0, maxD); else defilM = (int) Math.clamp(defilM - v * 18, 0, maxM);
		return true;
	}

	@Override public boolean charTyped(CharacterEvent e) {
		if (focus == null || !e.isAllowedChatCharacter() || tampon.length() >= 60) return false;
		tampon += e.codepointAsString();
		direct();
		return true;
	}

	@Override public boolean keyPressed(KeyEvent e) {
		if (focus != null) {
			if (e.key() == InputConstants.KEY_BACKSPACE) { if (!tampon.isEmpty()) tampon = e.hasControlDown() ? "" : tampon.substring(0, tampon.length() - 1); direct(); return true; }
			if (e.isPaste()) { tampon += minecraft.keyboardHandler.getClipboard().replaceAll("[\\r\\n]", ""); if (tampon.length() > 60) tampon = tampon.substring(0, 60); direct(); return true; }
			if (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_TAB || e.key() == InputConstants.KEY_ESCAPE) { quitterChamp(); return true; }
			return true;
		}
		if (Mirage.MENU.matches(e)) { onClose(); return true; }
		return super.keyPressed(e);
	}

	private void direct() { if ("recherche".equals(focus)) { recherche = tampon; defilM = 0; } }

	private void quitterChamp() {
		if (focus == null) return;
		Consumer<String> v = valider;
		String t = tampon;
		focus = null; valider = null;
		if (v != null) { v.accept(t); sauver(); }
	}

	private void sauver() { Cfg.enregistrer(); statut = "Enregistré."; }

	private void zone(float x, float y, float w, float h, Runnable a) {
		float y0 = Math.max(y, clipY0), y1 = Math.min(y + h, clipY1);
		if (y1 > y0) zones.add(new Zone(x, y0, w, y1 - y0, a));
	}
	private boolean dessus(float x, float y, float w, float h) { return mx >= x && mx < x + w && my >= Math.max(y, clipY0) && my < Math.min(y + h, clipY1); }

	// ───────────────────────── Rendu ─────────────────────────

	@Override
	public void renderBackground(GuiGraphics g, int x, int y, float f) { g.fill(0, 0, width, height, 0x90000000); }

	@Override
	public void render(GuiGraphics g, int sx, int sy, float f) {
		zones.clear();
		Theme t = Theme.actuel();
		ech = Math.min(width * .94f / L, height * .93f / H);
		ox = (width - L * ech) / 2; oy = (height - H * ech) / 2;
		mx = vx(sx); my = vy(sy);
		Dessin.repere(ox, oy, ech);
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(ech, ech);
		int bord = Theme.a(0x50, t.accent);
		Dessin.panneau(g, GX, 0, GW, H, Theme.a(0xEE, t.sombre), bord);
		Dessin.panneau(g, MX, 0, MW, H, Theme.a(0xEE, t.sombre), bord);
		Dessin.panneau(g, DX, 0, DW, H, Theme.a(0xEE, t.sombre), bord);
		if (Cfg.c.fondIllustre) {
			g.enableScissor(DX + 3, 3, DX + DW - 3, H - 3);
			g.blit(RenderPipelines.GUI_TEXTURED, Mirage.id("textures/gui/fond_" + t.fond + ".png"), DX + DW - 300 - 3, H - 300 - 3, 0, 0, 300, 300, 512, 512, 512, 512, Theme.a(0x48, t.accent));
			g.disableScissor();
		}
		particules(g, t);
		gauche(g, t);
		milieu(g, t);
		droite(g, t);
		g.pose().popMatrix();
	}

	private void particules(GuiGraphics g, Theme t) {
		float s = (Util.getMillis() - ouvert) / 1000f + 20;
		g.enableScissor(2, 2, L - 2, H - 2);
		for (int i = 0; i < 34; i++) {
			float a = i * 73.13f, v = 7 + i % 7 * 3, x = (a * 5.3f + (float) Math.sin(s * .6 + i) * 16) % L, y = (a * 2.9f + s * v) % (H + 20) - 10;
			if (t.particule == 'b') y = H - y;
			int c = Theme.a(0x30 + i % 4 * 0x18, t.accent), n = 2 + i % 3;
			if (t.particule == 'b' || t.particule == 'n') Dessin.sprite(g, Dessin.DISQUE, x, y, n + 1, n + 1, c);
			else {
				g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().rotate(s * (.5f + i % 5 * .2f) + i);
				g.fill(-n, -1, n, t.particule == 'c' ? 1 : 2, c);
				g.pose().popMatrix();
			}
		}
		g.disableScissor();
	}

	private void gauche(GuiGraphics g, Theme t) {
		int acc = Theme.a(0xFF, t.accent);
		Dessin.sprite(g, Dessin.LOGO, 12, 11, 20, 20, 0xFFFFFFFF);
		Dessin.titre(g, "Mirage Visuals", 38, 16, GW - 44, 1.12f, TXT);
		champ(g, t, "recherche", 10, 40, GW - 20, () -> recherche, s -> recherche = s, "Rechercher…");
		boolean stop = dessus(10, 148, GW - 20, 18);
		Dessin.carte(g, 10, 148, GW - 20, 18, stop ? 0x90A03030 : 0x50A03030, 0x60FF7A7A);
		Dessin.centre(g, "Tout couper", GW / 2f, 153, .9f, stop ? 0xFFFFFFFF : 0xFFFFB0B0, false);
		zone(10, 148, GW - 20, 18, () -> { Sons.clic(); quitterChamp(); Mirage.toutCouper(); statut = "Tout est coupé : le jeu est normal."; });
		Dessin.texte(g, "MODULES", 14, 67, .75f, GRIS, true);
		onglet(g, t, "Visuels", 78, !ongletClient, () -> { ongletClient = false; defilM = 0; });
		onglet(g, t, "Client", 100, ongletClient, () -> { ongletClient = true; defilM = 0; });
		Dessin.panneau(g, 14, 178, GW - 28, 190, Theme.a(0x40, t.carte), Theme.a(0x40, t.accent));
		avatar(g, t, 14, 182, GW - 28, 158);
		boolean d = dessus(24, 344, GW - 48, 17);
		Dessin.carte(g, 24, 344, GW - 48, 17, Theme.a(d ? 0xC0 : 0x90, t.carte), Theme.a(0x70, t.accent));
		Dessin.centre(g, "Personnaliser", GW / 2f, 348.5f, .9f, d ? acc : TXT, false);
		zone(24, 344, GW - 48, 17, () -> { Sons.clic(); quitterChamp(); allerA("avatar"); defilD = 0; });
	}

	private void onglet(GuiGraphics g, Theme t, String nom, int y, boolean actif, Runnable r) {
		boolean d = dessus(10, y, GW - 20, 19);
		if (actif || d) Dessin.carte(g, 10, y, GW - 20, 19, Theme.a(actif ? 0xE0 : 0x60, t.carte), actif ? Theme.a(0x50, t.accent) : 0);
		if (actif) g.fill(12, y + 4, 14, y + 15, Theme.a(0xFF, t.accent));
		Dessin.sprite(g, Dessin.DISQUE, 20, y + 7, 5, 5, actif ? Theme.a(0xFF, t.accent) : GRIS);
		Dessin.texte(g, nom, 32, y + 5.5f, 1, actif ? TXT : GRIS, actif);
		zone(10, y, GW - 20, 19, () -> { Sons.clic(); r.run(); });
	}

	private void milieu(GuiGraphics g, Theme t) {
		Dessin.texte(g, ongletClient ? "Client" : "Visuels", MX + 12, 13, 1.35f, TXT, true);
		if (!ongletClient) {
			petit(g, t, "Tous", MX + MW - 92, 13, 38, !seulementActifs, () -> { seulementActifs = false; defilM = 0; });
			petit(g, t, "Actifs", MX + MW - 51, 13, 42, seulementActifs, () -> { seulementActifs = true; defilM = 0; });
		}
		String q = recherche.trim().toLowerCase();
		List<Module> l = new ArrayList<>();
		if (q.isEmpty()) l.addAll(ongletClient ? CLIENT : VISUELS); else { l.addAll(VISUELS); l.addAll(CLIENT); }
		l.removeIf(m -> !q.isEmpty() && !(m.nom + m.desc).toLowerCase().contains(q) || seulementActifs && !ongletClient && (m.actif == null || !m.actif.getAsBoolean()));
		int y0 = 36, y1 = H - 10, pas = 32;
		maxM = Math.max(0, l.size() * pas - (y1 - y0)); defilM = Math.min(defilM, maxM);
		clip(g, MX + 4, y0, MX + MW - 4, y1);
		for (int i = 0; i < l.size(); i++) {
			Module m = l.get(i);
			int y = y0 + i * pas - defilM, x = MX + 9, w = MW - 22;
			boolean on = m.actif != null && m.actif.getAsBoolean(), sel = m.id.equals(page), d = dessus(x, y, w, pas - 4);
			Dessin.carte(g, x, y, w, pas - 4, on ? Theme.a(d ? 0xFF : 0xE0, melange(t.carte, t.accent, .16f)) : Theme.a(d ? 0x90 : 0x50, t.carte), sel ? Theme.a(0xC0, t.accent) : 0);
			if (on) g.fill(x + 1, y + 5, x + 3, y + pas - 9, Theme.a(0xFF, t.accent));
			Dessin.titre(g, m.nom, x + 10, y + 5, w - 44, 1, TXT);
			Dessin.texte(g, Dessin.tronquer(m.desc, w - 48, .75f, false), x + 10, y + 17, .75f, GRIS, false);
			zone(x, y, w, pas - 4, () -> { Sons.clic(); quitterChamp(); page = m.id; defilD = 0; });
			if (m.actif != null) inter(g, t, x + w - 28, y + 8, on, () -> { m.basculer.run(); sauver(); });
		}
		if (l.isEmpty()) Dessin.centre(g, "Aucun module", MX + MW / 2f, 60, 1, GRIS, false);
		finClip(g);
		barre(g, t, MX + MW - 9, y0, y1, defilM, maxM);
	}

	private void barre(GuiGraphics g, Theme t, int x, int y0, int y1, int d, int max) {
		if (max <= 0) return;
		int h = y1 - y0, b = Math.max(20, h * h / (h + max)), y = y0 + (h - b) * d / max;
		g.fill(x, y, x + 2, y + b, Theme.a(0x90, t.accent));
	}

	private void clip(GuiGraphics g, int x0, int y0, int x1, int y1) { g.enableScissor(x0, y0, x1, y1); clipY0 = y0; clipY1 = y1; }
	private void finClip(GuiGraphics g) { g.disableScissor(); clipY0 = -1; clipY1 = 9999; }

	private static int melange(int a, int b, float f) {
		int r = 0;
		for (int s = 0; s <= 16; s += 8) { int x = a >> s & 255, y = b >> s & 255; r |= (int) (x + (y - x) * f) << s; }
		return r;
	}

	// ───────────────────────── Composants ─────────────────────────

	private void petit(GuiGraphics g, Theme t, String s, int x, int y, int w, boolean on, Runnable r) {
		Dessin.carte(g, x, y, w, 13, on ? Theme.a(0xFF, t.accent) : Theme.a(0x70, t.carte), 0);
		Dessin.centre(g, s, x + w / 2f, y + 3, .8f, on ? Theme.SUR_ACCENT : GRIS, on);
		zone(x, y, w, 13, () -> { Sons.clic(); r.run(); });
	}

	private void inter(GuiGraphics g, Theme t, int x, int y, boolean on, Runnable r) {
		Dessin.sprite(g, Dessin.PILULE, x, y, 22, 11, on ? Theme.a(0xFF, t.accent) : 0x55FFFFFF);
		Dessin.sprite(g, Dessin.DISQUE, x + (on ? 12 : 1), y + 1, 9, 9, 0xFFFFFFFF);
		zone(x - 4, y - 4, 30, 19, () -> { Sons.clic(); r.run(); });
	}

	private void champ(GuiGraphics g, Theme t, String id, int x, int y, int w, Supplier<String> lire, Consumer<String> ecrire, String indice) {
		boolean f = id.equals(focus);
		Dessin.carte(g, x, y, w, 17, 0x90000000, Theme.a(f ? 0xE0 : 0x50, t.accent));
		String s = f ? tampon : lire.get();
		if (s.isEmpty() && !f) Dessin.texte(g, Dessin.tronquer(indice, w - 12, .9f, false), x + 6, y + 4.5f, .9f, 0xFF7C757D, false);
		else {
			while (Dessin.largeur(s, false, .9f) > w - 14 && !s.isEmpty()) s = f ? s.substring(1) : s.substring(0, s.length() - 1);
			Dessin.texte(g, s + (f && Util.getMillis() / 450 % 2 == 0 ? "|" : ""), x + 6, y + 4.5f, .9f, TXT, false);
		}
		zone(x, y, w, 17, () -> { if (id.equals(focus)) return; quitterChamp(); focus = id; tampon = lire.get(); valider = ecrire; });
	}

	private static final int CX = DX + 14, CW = DW - 30;

	private void libelle(GuiGraphics g, String s) { Dessin.texte(g, s, CX, cy, .85f, 0xFFD9CFD8, true); cy += 11; }

	private void note(GuiGraphics g, String s) {
		StringBuilder l = new StringBuilder();
		for (String m : s.split(" ")) {
			if (Dessin.largeur(l + " " + m, false, .8f) > CW) { Dessin.texte(g, l.toString(), CX, cy, .8f, GRIS, false); cy += Math.max(9, Math.round(Dessin.net(.8f) * 10)); l.setLength(0); }
			if (!l.isEmpty()) l.append(' ');
			l.append(m);
		}
		Dessin.texte(g, l.toString(), CX, cy, .8f, GRIS, false);
		cy += 14;
	}

	private void ligneChamp(GuiGraphics g, Theme t, String id, String nom, Supplier<String> lire, Consumer<String> ecrire, String indice) {
		libelle(g, nom);
		champ(g, t, id, CX, cy, CW, lire, ecrire, indice);
		cy += 23;
	}

	private void deux(GuiGraphics g, Theme t, String i1, String n1, Supplier<String> l1, Consumer<String> e1, String i2, String n2, Supplier<String> l2, Consumer<String> e2) {
		int w = (CW - 8) / 2;
		Dessin.texte(g, n1, CX, cy, .85f, 0xFFD9CFD8, true);
		Dessin.texte(g, n2, CX + w + 8, cy, .85f, 0xFFD9CFD8, true);
		cy += 11;
		champ(g, t, i1, CX, cy, w, l1, e1, i1.equals("nom") ? Texte.pseudoReel() : "");
		champ(g, t, i2, CX + w + 8, cy, w, l2, e2, "");
		cy += 23;
	}

	private void ligneInter(GuiGraphics g, Theme t, String nom, boolean on, Runnable r) {
		Dessin.carte(g, CX, cy, CW, 19, Theme.a(0x60, t.carte), 0);
		Dessin.texte(g, nom, CX + 8, cy + 5.5f, .9f, TXT, false);
		inter(g, t, CX + CW - 28, cy + 4, on, () -> { r.run(); sauver(); });
		cy += 23;
	}

	private void deuxInter(GuiGraphics g, Theme t, String n1, boolean o1, Runnable r1, String n2, boolean o2, Runnable r2) {
		int w = (CW - 6) / 2;
		for (int i = 0; i < 2; i++) {
			int x = CX + i * (w + 6);
			Runnable r = i == 0 ? r1 : r2;
			Dessin.carte(g, x, cy, w, 19, Theme.a(0x60, t.carte), 0);
			Dessin.texte(g, i == 0 ? n1 : n2, x + 8, cy + 5.5f, .9f, TXT, false);
			inter(g, t, x + w - 28, cy + 4, i == 0 ? o1 : o2, () -> { quitterChamp(); r.run(); sauver(); });
		}
		cy += 23;
	}

	private void paiements(GuiGraphics g) {
		libelle(g, "Derniers paiements simulés");
		if (Stats.paiements.isEmpty()) { note(g, "Aucun pour l'instant."); return; }
		for (Stats.Paiement p : List.copyOf(Stats.paiements)) {
			Dessin.texte(g, p.qui(), CX, cy, .85f, GRIS, false);
			String v = (p.montant() < 0 ? "-$" : "+$") + Texte.court(Math.abs(p.montant()));
			Dessin.texte(g, v, CX + CW - Dessin.largeur(v, true, .85f), cy, .85f, p.montant() < 0 ? 0xFFFF7A7A : 0xFF7CF29A, true);
			cy += 11;
		}
		cy += 4;
	}

	private void bouton(GuiGraphics g, Theme t, String nom, int x, int w, boolean plein, Runnable r) {
		boolean d = dessus(x, cy, w, 18);
		Dessin.carte(g, x, cy, w, 18, plein ? Theme.a(d ? 0xFF : 0xE8, t.accent) : Theme.a(d ? 0xD0 : 0x80, t.carte), plein ? 0 : Theme.a(d ? 0xB0 : 0x60, t.accent));
		Dessin.centre(g, Dessin.tronquer(nom, w - 8, .9f, plein), x + w / 2f, cy + 5, .9f, plein ? Theme.SUR_ACCENT : TXT, plein);
		zone(x, cy, w, 18, () -> { Sons.clic(); r.run(); });
	}

	private void boutonLigne(GuiGraphics g, Theme t, String nom, boolean plein, Runnable r) { bouton(g, t, nom, CX, CW, plein, r); cy += 23; }

	private void curseur(GuiGraphics g, Theme t, String nom, double v, double min, double max, DoubleConsumer r) {
		Dessin.texte(g, nom, CX, cy, .85f, TXT, false);
		cy += 12;
		double f = Math.clamp((v - min) / (max - min), 0, 1);
		g.fill(CX, cy + 2, CX + CW, cy + 5, 0x40FFFFFF);
		g.fill(CX, cy + 2, CX + (int) (CW * f), cy + 5, Theme.a(0xFF, t.accent));
		Dessin.sprite(g, Dessin.DISQUE, CX + (float) (CW * f) - 4, cy - .5f, 8, 8, 0xFFFFFFFF);
		zone(CX - 4, cy - 5, CW + 8, 16, () -> {
			quitterChamp(); glisseX = CX; glisseW = CW; glisse = x -> r.accept(min + x * (max - min)); glisse.accept(Math.clamp((mx - CX) / CW, 0, 1));
		});
		cy += 15;
	}

	private void cycle(GuiGraphics g, Theme t, String nom, String[][] choix, Supplier<String> lire, Consumer<String> ecrire) {
		int i = 0;
		for (int k = 0; k < choix.length; k++) if (choix[k][0].equals(lire.get())) i = k;
		int s = (i + 1) % choix.length;
		boutonLigne(g, t, nom + " : " + choix[i][1], false, () -> { ecrire.accept(choix[s][0]); sauver(); });
	}

	private static void nombre(String s, DoubleConsumer r) { double v = Texte.lire(s); if (!Double.isNaN(v)) r.accept(v); }

	private static void icone(GuiGraphics g, Item i, float x, float y, float e) {
		Apparences.brut = true;
		g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(e, e);
		g.renderFakeItem(new ItemStack(i), 0, 0);
		g.pose().popMatrix();
		Apparences.brut = false;
	}

	/** Champ d'objet avec icône et propositions pendant la saisie. */
	private void champObjet(GuiGraphics g, Theme t, String id, String nom, Supplier<String> lire, Consumer<String> ecrire) {
		libelle(g, nom);
		champ(g, t, id, CX, cy, CW - 22, lire, ecrire, "ex. sable, copper_chestplate…");
		Item i = Apparences.objet(id.equals(focus) ? tampon : lire.get());
		if (i != Items.AIR) icone(g, i, CX + CW - 17, cy + .5f, 1);
		cy += 20;
		if (id.equals(focus)) for (Item p : Apparences.chercher(tampon, 5)) {
			String k = BuiltInRegistries.ITEM.getKey(p).toString();
			boolean d = dessus(CX, cy, CW, 13);
			g.fill(CX, cy, CX + CW, cy + 13, d ? Theme.a(0xC0, t.carte) : 0x80000000);
			icone(g, p, CX + 3, cy + 1, .7f);
			Dessin.texte(g, Dessin.tronquer(p.getName(new ItemStack(p)).getString() + "  ·  " + k.replace("minecraft:", ""), CW - 24, .8f, false), CX + 18, cy + 3, .8f, TXT, false);
			zone(CX, cy, CW, 13, () -> { focus = null; valider = null; ecrire.accept(k); sauver(); });
			cy += 13;
		}
		cy += 4;
	}

	// ───────────────────────── Page de droite ─────────────────────────

	private void droite(GuiGraphics g, Theme t) {
		Module m = VISUELS.stream().filter(x -> x.id.equals(page)).findFirst().orElseGet(() -> CLIENT.stream().filter(x -> x.id.equals(page)).findFirst().orElse(VISUELS.getFirst()));
		Dessin.titre(g, m.nom, CX, 12, CW - 34, 1.35f, TXT);
		Dessin.texte(g, m.desc, CX, 26, .8f, GRIS, false);
		if (m.actif != null) inter(g, t, DX + DW - 38, 14, m.actif.getAsBoolean(), () -> { m.basculer.run(); sauver(); });
		int y0 = 40, y1 = H - 20;
		clip(g, DX + 4, y0, DX + DW - 4, y1);
		cy = y0 + 4 - defilD;
		contenu(g, t, m.id);
		int bas = cy + defilD;
		finClip(g);
		maxD = Math.max(0, bas - y1 + 4); defilD = Math.min(defilD, maxD);
		barre(g, t, DX + DW - 8, y0, y1, defilD, maxD);
		Dessin.texte(g, statut, CX, H - 14, .75f, GRIS, false);
	}

	private void contenu(GuiGraphics g, Theme t, String id) {
		Cfg c = Cfg.c;
		int demi = (CW - 8) / 2;
		switch (id) {
			case "butin" -> {
				essai(g, t, "M'en donner un de chaque", c.butin, () -> c.butin = true, () -> {
					int n = 0;
					for (Cfg.Echange e : c.echanges) n += Fantomes.ranger(minecraft.player.getInventory(), new ItemStack(Apparences.objet(e.de))) == 0 ? 1 : 0;
					statut = n + " faux objets ajoutés à ton inventaire.";
				});
				libelle(g, "Packs tout prêts");
				for (int i = 0; i < 3; i++) { int n = i, w = (CW - 8) / 3; bouton(g, t, PACKS_NOMS[i], CX + i * (w + 4), w, false, () -> pack(n)); }
				cy += 25;
				champObjet(g, t, "de", "Objet réel", () -> de, s -> de = resoudre(s));
				champObjet(g, t, "vers", "Affiché comme", () -> vers, s -> vers = resoudre(s));
				ligneChamp(g, t, "prix", "Prix affiché à l'unité", () -> prix, s -> prix = s, "ex. 685M");
				bouton(g, t, "Ajouter", CX, demi, true, this::ajouterEchange);
				bouton(g, t, "Objet en main", CX + demi + 8, demi, false, () -> { quitterChamp(); de = Apparences.idDe(minecraft.player.getMainHandItem()).orElse(de); });
				cy += 25;
				for (Cfg.Echange e : List.copyOf(c.echanges)) {
					Dessin.carte(g, CX, cy, CW, 18, Theme.a(0x60, t.carte), 0);
					icone(g, Apparences.objet(e.de), CX + 4, cy + 2, .85f);
					Dessin.texte(g, "→", CX + 21, cy + 5, .9f, GRIS, false);
					icone(g, Apparences.objet(e.vers), CX + 32, cy + 2, .85f);
					Dessin.texte(g, Dessin.tronquer(Apparences.nom(e.vers), CW - 120, .85f, false), CX + 50, cy + 5.5f, .85f, TXT, false);
					String p = "$ " + Texte.court(e.prix);
					Dessin.texte(g, p, CX + CW - 22 - Dessin.largeur(p, true, .85f), cy + 5.5f, .85f, 0xFF7CF29A, true);
					Dessin.texte(g, "×", CX + CW - 13, cy + 4, 1.1f, 0xFFFF7A7A, true);
					zone(CX + CW - 18, cy, 18, 18, () -> { Sons.clic(); c.echanges.remove(e); sauver(); statut = "Retiré : " + Apparences.nom(e.de); });
					cy += 21;
				}
				ligneInter(g, t, "Prix sous le nom des faux objets", c.prixObjets, () -> c.prixObjets ^= true);
				ligneInter(g, t, "Prix aussi écrit sous l'icône", c.prixIcone, () -> c.prixIcone ^= true);
				note(g, "Survole un faux objet : son prix est juste sous son nom, comme sur le serveur. Les objets des coffres et du regear suivent les cours vus en décembre.");
				ligneInter(g, t, "Faux /sell (coffre de vente)", c.fauxVendre, () -> c.fauxVendre ^= true);
			}
			case "solde" -> {
				essai(g, t, "Taper /bal maintenant", c.solde, () -> c.solde = true, () -> { fermerPuis(() -> Argent.commande("bal")); });
				ligneChamp(g, t, "montant", "Solde", () -> Texte.complet(c.montant), s -> nombre(s, v -> c.montant = v), "ex. 67T, 25.8B, 1000000");
				for (int i = 0; i < 4; i++) { double v = new double[]{1e6, 1e9, 118e9, 67e12}[i]; int w = (CW - 12) / 4; bouton(g, t, "$ " + Texte.court(v), CX + i * (w + 4), w, false, () -> { quitterChamp(); c.montant = v; sauver(); }); }
				cy += 25;
				String[] ops = {"÷ 2", "− 10 %", "+ 10 %", "× 2"};
				double[] fs = {.5, .9, 1.1, 2};
				for (int i = 0; i < 4; i++) { double f = fs[i]; int w = (CW - 12) / 4; bouton(g, t, ops[i], CX + i * (w + 4), w, false, () -> { quitterChamp(); c.montant = Math.min(999e15, Math.round(c.montant * f)); sauver(); }); }
				cy += 25;
				ligneInter(g, t, "Faux /baltop (classement)", c.fauxClassement, () -> c.fauxClassement ^= true);
				boutonLigne(g, t, "Voir le /baltop", false, () -> { c.solde = c.fauxClassement = true; sauver(); fermerPuis(() -> Argent.commande("baltop")); });
				note(g, "Tape /bal, /balance ou /money : la réponse affiche ce montant. /baltop te place dans un classement inventé.");
			}
			case "paiement" -> {
				deux(g, t, "pqui", "Joueur", () -> pQui, s -> pQui = s, "pcombien", "Montant", () -> pCombien, s -> pCombien = s);
				essai(g, t, "Payer (faux)", c.paiement, () -> c.paiement = true, () -> { String q = pQui, m = pCombien; fermerPuis(() -> Argent.payer(q, Texte.lire(m))); });
				ligneChamp(g, t, "taxe", "Taxe (%)", () -> Texte.court(c.taxe).equals("2") ? "2" : String.valueOf(c.taxe), s -> nombre(s, v -> c.taxe = Math.clamp(v, 0, 100)), "2");
				ligneInter(g, t, "Son de paiement", c.sonPaiement, () -> c.sonPaiement ^= true);
				ligneInter(g, t, "M'avertir avant un VRAI /pay", c.alerteVraiPay, () -> c.alerteVraiPay ^= true);
				paiements(g);
				note(g, "Tape /pay Joueur 100M : rien ne part au serveur, le joueur ne reçoit rien. Si ce module est coupé, un vrai /pay demande une confirmation.");
				touche(g, t, "Activer / couper", Mirage.PAIEMENT);
			}
			case "maj" -> {
				deux(g, t, "mqui", "Joueur", () -> mQui, s -> mQui = s, "mcombien", "Son solde", () -> mCombien, s -> mCombien = s);
				essai(g, t, "Choisir ce solde", c.majSolde, () -> c.majSolde = true, () -> {
					double v = Texte.lire(mCombien);
					if (mQui.isBlank() || Double.isNaN(v)) { statut = "Pseudo ou montant invalide."; return; }
					c.soldes.put(mQui.trim().toLowerCase(java.util.Locale.ROOT), v);
					sauver();
					statut = "/bal " + mQui.trim() + " affichera $" + Texte.court(v) + ".";
				});
				for (var e : List.copyOf(c.soldes.entrySet())) {
					String k = e.getKey(), p = "$ " + Texte.court(e.getValue());
					Dessin.carte(g, CX, cy, CW, 18, Theme.a(0x60, t.carte), 0);
					Dessin.texte(g, Dessin.tronquer(k, CW - 110, .85f, false), CX + 8, cy + 5.5f, .85f, TXT, false);
					Dessin.texte(g, p, CX + CW - 22 - Dessin.largeur(p, true, .85f), cy + 5.5f, .85f, 0xFF7CF29A, true);
					Dessin.texte(g, "×", CX + CW - 13, cy + 4, 1.1f, 0xFFFF7A7A, true);
					zone(CX + CW - 18, cy, 18, 18, () -> { Sons.clic(); c.soldes.remove(k); sauver(); });
					cy += 21;
				}
				note(g, "Après un faux /pay, « /bal Joueur » ajoute la somme versée à son solde. En solo, le solde de départ est inventé ; sur un serveur, il vient de la vraie réponse. Un solde choisi ici passe avant.");
			}
			case "stats" -> {
				essai(g, t, "Ouvrir la fenêtre /stats", c.stats, () -> c.stats = true, () -> minecraft.setScreen(FauxCoffre.stats()));
				ligneInter(g, t, "Garder le tableau du serveur", c.tableauServeur, () -> c.tableauServeur ^= true);
				note(g, "Sur un serveur, ses icônes restent les siennes : seules les valeurs changent. Sinon, voici le tableau affiché :");
				int haut = Stats.apercu(g, CX + CW / 2f, cy);
				cy += haut + 8;
				String[] profils = {"Débutant", "Riche", "Star", "Légende"};
				for (int i = 0; i < 4; i++) { int n = i, w = (CW - 12) / 4; bouton(g, t, profils[i], CX + i * (w + 4), w, false, () -> { quitterChamp(); Stats.profil(n); sauver(); statut = "Profil « " + profils[n] + " » appliqué."; }); }
				cy += 25;
				deux(g, t, "nom", "Nom", () -> c.nom, s -> c.nom = s, "morts", "Morts", () -> c.morts, s -> c.morts = s);
				deux(g, t, "argent", "Argent", () -> Texte.precis(c.montant), s -> nombre(s, v -> c.montant = v), "temps", "Temps de jeu", () -> c.temps, s -> { if (!s.equals(c.temps)) c.minutesJouees = 0; c.temps = s; });
				deux(g, t, "eclats", "Éclats", () -> c.eclats, s -> c.eclats = s, "equipe", "Équipe", () -> c.equipe, s -> c.equipe = s);
				deux(g, t, "elim", "Éliminations", () -> c.eliminations, s -> c.eliminations = s, "region", "Région", () -> c.region, s -> c.region = s);
				deuxInter(g, t, "Argent", c.sArgent, () -> c.sArgent ^= true, "Éclats", c.sEclats, () -> c.sEclats ^= true);
				deuxInter(g, t, "Éliminations", c.sEliminations, () -> c.sEliminations ^= true, "Morts", c.sMorts, () -> c.sMorts ^= true);
				deuxInter(g, t, "Temps", c.sTemps, () -> c.sTemps ^= true, "Équipe, région", c.sEquipe, () -> c.sEquipe ^= true);
				deuxInter(g, t, "Vivantes", c.statsVivantes, () -> c.statsVivantes ^= true, "Faux /stats", c.sCommande, () -> c.sCommande ^= true);
				note(g, "Vivantes : le solde défile, le temps de jeu avance, +1 mort quand tu meurs, +1 élimination quand tu élimines un joueur (si la valeur est un nombre entier).");
				ligneInter(g, t, "Gagner des éclats en jouant", c.eclatsEnJouant, () -> c.eclatsEnJouant ^= true);
				libelle(g, "Fenêtre /stats");
				deux(g, t, "poses", "Blocs posés", () -> c.blocsPoses, s -> c.blocsPoses = s, "casses", "Blocs cassés", () -> c.blocsCasses, s -> c.blocsCasses = s);
				deux(g, t, "depense", "Dépensé", () -> c.depense, s -> c.depense = s, "vendu", "Gagné avec /sell", () -> c.vendu, s -> c.vendu = s);
				curseur(g, t, "Taille : " + Math.round(c.tailleStats * 100) + " %", c.tailleStats, .6, 1.6, v -> c.tailleStats = Math.round(v * 20) / 20.0);
				curseur(g, t, "Fond : " + Math.round(c.fondStats * 100) + " %", c.fondStats, 0, .9, v -> c.fondStats = v);
				curseur(g, t, "Hauteur à l'écran : " + Math.round(c.hauteurStats * 100) + " %", c.hauteurStats, 0, 1, v -> c.hauteurStats = v);
				paiements(g);
			}
			case "media" -> {
				ligneChamp(g, t, "pmedia", "Pseudo affiché", () -> c.pseudoMedia, s -> c.pseudoMedia = s, Texte.pseudoReel());
				libelle(g, "Grade");
				for (int i = 0; i < GRADES.length; i++) { String[] x = GRADES[i]; int w = (CW - 12) / 4; bouton(g, t, x[1], CX + i % 4 * (w + 4), w, x[0].equals(c.grade), () -> { quitterChamp(); c.grade = x[0]; sauver(); }); if (i % 4 == 3) cy += 21; }
				cy += 3;
				if (c.grade.equals("texte")) {
					ligneChamp(g, t, "badge", "Texte du grade", () -> c.badge, s -> c.badge = s, "ex. YOUTUBE");
					cycle(g, t, "Couleur", COULEURS, () -> c.couleurBadge, s -> c.couleurBadge = s);
				}
				Component nom = Texte.pseudoMedia(), argent = Texte.argent(c.montant);
				Dessin.carte(g, CX, cy, CW, 34, 0x90000000, 0);
				g.drawString(font, nom, CX + CW / 2 - font.width(nom) / 2, cy + 7, 0xFFFFFFFF, true);
				if (c.argentTete) g.drawString(font, argent, CX + CW / 2 - font.width(argent) / 2, cy + 18, 0xFFFFFFFF, true);
				cy += 40;
				ligneInter(g, t, "Étiquette sur ma tête (vue F5)", c.etiquette, () -> c.etiquette ^= true);
				ligneInter(g, t, "Argent sous le pseudo", c.argentTete, () -> c.argentTete ^= true);
				note(g, "Visible par toi seul : liste Tab, chat, tableau et étiquette. La caméra rose est le grade des médias. L'argent s'affiche si « Faux solde » ou « Fausses stats » est actif.");
			}
			case "skelly" -> {
				essai(g, t, "Poser 64 spawners devant moi", c.skelly, () -> c.skelly = true, () -> fermerPuis(() -> Mirage.spawners(64)));
				cycle(g, t, "Créature", java.util.Arrays.stream(Creature.values()).map(x -> new String[]{x.id, x.nom}).toArray(String[][]::new), () -> c.typeSkelly, s -> c.typeSkelly = s);
				champObjet(g, t, "oskelly", "Objet transformé en spawner", () -> c.objetSkelly, s -> c.objetSkelly = resoudre(s));
				ligneChamp(g, t, "nskelly", "Nom", () -> c.nomSkelly, s -> c.nomSkelly = s, Apparences.nomSkelly());
				ligneChamp(g, t, "pskelly", "Prix à l'unité", () -> Texte.precis(c.prixSkelly), s -> nombre(s, v -> c.prixSkelly = v), "15M");
				curseur(g, t, String.format("Production : %.2f/s par spawner", c.debitSkelly), c.debitSkelly, .01, 1, v -> c.debitSkelly = v);
				note(g, "Pose l'objet : un spawner apparaît. Clic droit dessus avec d'autres spawners pour empiler (accroupi : toute la pile), à main nue pour ouvrir le butin.");
				touche(g, t, "Activer / couper", Mirage.SKELLY);
			}
			case "elytre" -> {
				essai(g, t, "Décoller", c.elytre, () -> c.elytre = true, () -> fermerPuis(() -> Vol.decoller(minecraft.player)));
				curseur(g, t, String.format("Puissance des fusées : %.0f %%", c.puissance / 1.5 * 100), c.puissance, .6, 4, v -> c.puissance = v);
				ligneInter(g, t, "Décompter les fusées utilisées", c.fuseeConsommee, () -> c.fuseeConsommee ^= true);
				note(g, "Équipe un plastron en cuivre : il a l'apparence des élytres, et sans lui tu ne voles pas. Saute, puis appuie encore sur saut. Fusée en main : clic droit pour accélérer.");
				ligneInter(g, t, "Vraiment voler en solo", c.volReel, () -> { if (!Vol.actif()) c.volReel ^= true; });
				note(g, "Le vol est seulement visuel : ton personnage reste sur place et tu y reviens en te posant. Sur un serveur public, tu voles à 40 blocs autour de lui au maximum.");
			}
			case "schema" -> {
				apercu(g, t);
				boutonLigne(g, t, Blocs.posee() ? "Faire disparaître la base" : "Faire apparaître autour de moi", true, () -> { String f = c.fichier; if (Blocs.posee()) fermerPuis(Blocs::faireDisparaitre); else fermerPuis(() -> Schemas.apparaitre(f)); });
				touche(g, t, "Apparaître / disparaître", Mirage.BASE);
				touche(g, t, "Passer à la base suivante", Mirage.SUIVANTE);
				cy += 3;
				bouton(g, t, "Poser devant moi", CX, demi, false, () -> placerSchema(true));
				bouton(g, t, "Entrer (fondu)", CX + demi + 8, demi, false, () -> { String f = c.fichier; fermerPuis(() -> Schemas.arriver(f)); });
				cy += 23;
				int q = (CW - 12) / 4;
				bouton(g, t, "Tourner", CX, q, false, () -> bouger(() -> Schemas.tourner(minecraft.level)));
				bouton(g, t, "Monter", CX + q + 4, q, false, () -> bouger(() -> Schemas.decaler(minecraft.level, 1)));
				bouton(g, t, "Baisser", CX + 2 * (q + 4), q, false, () -> bouger(() -> Schemas.decaler(minecraft.level, -1)));
				bouton(g, t, "Retirer", CX + 3 * (q + 4), q, false, () -> { Blocs.enleverSchema(minecraft.level); statut = "Fausse base retirée d'un coup."; });
				cy += 26;
				if (Corps.decale()) boutonLigne(g, t, "Revenir à mon personnage", false, () -> fermerPuis(() -> Corps.revenir(minecraft.player)));
				List<String> tous = fichiers();
				if (rubrique < 0) rubrique = Schemas.rubrique(c.fichier);
				// Chaque onglet a la largeur de son texte en gras, le reste est partagé.
				float[] larg = new float[4];
				float reste = CW - 9;
				for (int i = 0; i < 4; i++) reste -= larg[i] = Dessin.largeur(RUBRIQUES[i], true, .9f) + 9;
				for (int i = 0, x = CX; i < 4; i++) { int n = i, w = i == 3 ? CX + CW - x : (int) Math.ceil(larg[i] + Math.max(0, reste) / 4); bouton(g, t, RUBRIQUES[i], x, w, rubrique == i, () -> rubrique = n); x += w + 3; }
				cy += 24;
				List<String> l = tous.stream().filter(n -> Schemas.rubrique(n) == rubrique).toList();
				for (int i = 0; i < l.size(); i++) {
					String n = l.get(i);
					bouton(g, t, Schemas.titre(n), i % 2 == 0 ? CX : CX + demi + 8, demi, n.equals(c.fichier), () -> { c.fichier = n; sauver(); Schemas.prechauffer(); statut = Schemas.titre(n) + " choisi."; });
					if (i % 2 == 1 || i == l.size() - 1) cy += 21;
				}
				Schemas.Credit k = Schemas.credit(c.fichier);
				if (rubrique == 2) {
					if (l.isEmpty()) note(g, "Aucun pack installé. Mets « mirage-stashs-createurs » dans ton dossier mods pour y trouver de vrais stashs de joueurs.");
					else if (k != null) {
						note(g, Schemas.titre(c.fichier) + " : construit par " + k.auteur() + ". Pense à le citer dans ta vidéo.");
						if (k.lien().startsWith("https://")) boutonLigne(g, t, "Voir la publication d'origine", false, () -> Util.getPlatform().openUri(k.lien()));
					}
				}
				if (rubrique == 3) {
					note(g, "Glisse un .litematic, un .schem ou un .zip sur cette fenêtre pour l'ajouter. Les schémas de Litematica et de Donut Schematics apparaissent ici tout seuls.");
					bouton(g, t, "Trouver des stashs", CX, demi, false, () -> Util.getPlatform().openUri("https://donut.build/schematics"));
					bouton(g, t, "Ouvrir le dossier", CX + demi + 8, demi, false, () -> Util.getPlatform().openPath(Schemas.DOSSIER));
					cy += 23;
				}
				cy += 4;
				boutonLigne(g, t, "Enregistrer mes changements", false, () -> bouger(() -> { String f = Schemas.enregistrer(minecraft.level); listeFichiers = null; c.fichier = f; rubrique = 3; sauver(); statut = "Enregistré : " + Schemas.titre(f); }));
				ligneInter(g, t, "La base pousse du sol", c.vague, () -> c.vague ^= true);
				if (c.vague) {
					curseur(g, t, String.format("Durée : %.1f s", c.dureeVague), c.dureeVague, .4, 6, v -> c.dureeVague = Math.round(v * 10) / 10.0);
					ligneInter(g, t, "Bruits de construction", c.sonVague, () -> c.sonVague ^= true);
				}
				deuxInter(g, t, "Blocs solides", c.collisions, () -> c.collisions ^= true, "Coffres pleins", c.coffresPleins, () -> { c.coffresPleins ^= true; Coffres.refaire(); });
				ligneInter(g, t, "Cadres et présentoirs d'armure", c.decor, () -> c.decor ^= true);
				curseur(g, t, "Clarté de la base : " + Math.round(c.clarte * 100) + " %", c.clarte, 0, 1, v -> c.clarte = Math.round(v * 20) / 20.0);
				curseur(g, t, c.reculCamera <= 4 ? "Caméra F5 : distance normale" : String.format("Caméra F5 : à %.1f blocs", c.reculCamera), c.reculCamera, 4, 12, v -> c.reculCamera = Math.round(v * 2) / 2.0);
				ligneInter(g, t, "Cacher l'extérieur", c.cacherExterieur, () -> c.cacherExterieur ^= true);
				ligneInter(g, t, "Cacher cartes et coordonnées", c.cacherPosition, () -> c.cacherPosition ^= true);
				note(g, "Stashs : frappe le bloc musical de la station pour te rééquiper. Clic droit sur une armure pour l'enfiler, sur un coffre pour l'ouvrir, sur un levier pour les lampes.");
				note(g, "Pour filmer comme en vidéo : vue F5 de face, champ de vision « Quake Pro », puis la touche. Tu ne bouges pas, la base pousse autour de toi ; la même touche rend le terrain.");
				note(g, "Coffres de l'Ender, bougies, cloches et étagères réagissent au clic droit. Un panneau que tu poses s'écrit comme un vrai, sans que le serveur le sache.");
				note(g, "Pose et casse des blocs comme d'habitude (clic molette : 64 du bloc visé). Enregistre avant de tourner, déplacer ou retirer la base. Blocs affichés : " + Blocs.nombreSchema() + ".");
			}
			case "regear" -> {
				boutonLigne(g, t, "Me rééquiper maintenant", true, () -> fermerPuis(Regear::surPlace));
				cy += 3;
				cycle(g, t, "Kit", Kits.NOMS, () -> c.kit, s -> c.kit = s);
				Kits.Kit kit = kitApercu(c.kit);
				Dessin.carte(g, CX, cy, CW, 44, 0x70000000, 0);
				for (int i = 0; i < 4; i++) pile(g, kit.armure()[i], CX + 12 + i * 24, cy + 4);
				pile(g, kit.secondaire(), CX + 12 + 5 * 24, cy + 4);
				for (int i = 0; i < 9; i++) if (kit.cases()[i] != null) pile(g, kit.cases()[i], CX + 12 + i * 24, cy + 24);
				cy += 50;
				boutonLigne(g, t, "Rendre mon vrai inventaire", false, () -> { Regear.rendre(); statut = "Ton vrai inventaire est de nouveau affiché."; });
				note(g, "Dans un stash, frappe le bloc musical (ou appuie sur le bouton) de la station : les distributeurs enfilent l'armure, puis la barre et l'inventaire se remplissent, et le stock des coffres baisse.");
				note(g, "Marche aussi dans les schémas que tu ajoutes, dès qu'il y a 4 distributeurs autour du bloc musical, du bouton ou du levier.");
				note(g, "Visuel seulement : ta vraie armure et tes vrais objets ne changent pas. /mirage regear le lance depuis le chat.");
			}
			case "retouche" -> {
				ligneChamp(g, t, "rnom", "Nom", () -> rNom, s -> rNom = s, "inchangé");
				ligneChamp(g, t, "rnombre", "Quantité", () -> rNombre, s -> rNombre = s, "64");
				cycle(g, t, "Couleur du nom", COULEURS, () -> rCouleur, s -> rCouleur = s);
				ligneInter(g, t, "Enchantements au maximum", rEnchante, () -> rEnchante ^= true);
				ligneInter(g, t, "Brillance d'enchantement", rBrille, () -> rBrille ^= true);
				bouton(g, t, "Appliquer à l'objet en main", CX, CW, true, this::retoucher);
				cy += 23;
				boutonLigne(g, t, "Annuler toutes les retouches", false, () -> { Fantomes.vider(); statut = "Retouches annulées."; });
				note(g, "Change l'affichage de la case (barre et inventaire) jusqu'à ce que son contenu réel bouge.");
			}
			case "commandes" -> {
				essai(g, t, "Ouvrir les fausses enchères", c.commandes, () -> c.commandes = true, () -> minecraft.setScreen(Marche.encheres("", 0, 0)));
				boutonLigne(g, t, "Ouvrir les faux ordres", false, () -> { if (!c.commandes) { c.commandes = true; sauver(); } minecraft.setScreen(Marche.ordres(0)); });
				ligneInter(g, t, "Faux /ah (hôtel des ventes)", c.fauxEncheres, () -> c.fauxEncheres ^= true);
				ligneInter(g, t, "Faux /order (ordres)", c.fauxOrdres, () -> c.fauxOrdres ^= true);
				note(g, "/ah totem cherche un objet. /ah sell 11k met en vente ce que tu tiens : un joueur inventé l'achète quelques secondes plus tard et ton faux solde monte.");
				note(g, "Dans les ordres, clique pour livrer ce que tu as à l'écran dans ton inventaire. Rien n'est envoyé au serveur.");
				ligneChamp(g, t, "pcom", "Pseudo affiché dans les menus", () -> c.pseudoCommandes, s -> c.pseudoCommandes = s, Texte.pseudoReel());
			}
			case "recettes" -> {
				cycle(g, t, "Message", new String[][]{{"paiements", "Paiements reçus"}, {"ventes", "Ventes aux enchères"}, {"melange", "Les deux"}}, () -> c.typeRecette, s -> c.typeRecette = s);
				deux(g, t, "rmin", "Minimum", () -> Texte.precis(c.recetteMin), s -> nombre(s, v -> c.recetteMin = v), "rmax", "Maximum", () -> Texte.precis(c.recetteMax), s -> nombre(s, v -> c.recetteMax = v));
				curseur(g, t, String.format("Temps entre deux paiements : %.2f s", c.recetteDelai), c.recetteDelai, .05, 10, v -> c.recetteDelai = v);
				ligneInter(g, t, "Délai irrégulier", c.recetteAleatoire, () -> c.recetteAleatoire ^= true);
				ligneInter(g, t, "Ajouter au faux solde", c.recetteCredite, () -> c.recetteCredite ^= true);
				boutonLigne(g, t, Simulation.recettesActives() ? "Arrêter" : "Démarrer", true, Simulation::basculerRecettes);
				touche(g, t, "Marche / arrêt", Mirage.RECETTE_AUTO);
				touche(g, t, "Un seul paiement", Mirage.RECETTE_UNE);
				note(g, "Pseudos inventés, messages visibles par toi seul.");
				paiements(g);
			}
			case "tp" -> {
				curseur(g, t, String.format("Temps entre deux demandes : %.2f s", c.tpDelai), c.tpDelai, .05, 10, v -> c.tpDelai = v);
				ligneInter(g, t, "Délai irrégulier", c.tpAleatoire, () -> c.tpAleatoire ^= true);
				cycle(g, t, "Demande", new String[][]{{"ici", "Vers lui"}, {"moi", "Vers moi"}, {"melange", "Les deux"}}, () -> c.typeTp, s -> c.typeTp = s);
				ligneInter(g, t, "/tpaccept mène à la fausse base", c.tpVersBase, () -> c.tpVersBase ^= true);
				boutonLigne(g, t, Simulation.tpActifs() ? "Arrêter" : "Démarrer", true, Simulation::basculerTp);
				touche(g, t, "Marche / arrêt", Mirage.TP_AUTO);
				touche(g, t, "Une seule demande", Mirage.TP_UNE);
			}
			case "reglages" -> {
				ligneInter(g, t, "Fond illustré", c.fondIllustre, () -> c.fondIllustre ^= true);
				ligneInter(g, t, "Messages simulés en anglais", c.messagesAnglais, () -> c.messagesAnglais ^= true);
				curseur(g, t, "Volume des clics : " + (int) (c.volumeSon * 100) + " %", c.volumeSon, 0, 1, v -> c.volumeSon = v);
				cycle(g, t, "Son du menu", new String[][]{{"goutte", "Goutte"}, {"bulle", "Bulle"}, {"cristal", "Cristal"}, {"aucun", "Aucun"}}, () -> c.son, s -> { c.son = s; Sons.clic(); });
				String[][] mus = {{"oasis", "Oasis"}, {"dunes", "Dunes"}, {"minuit", "Minuit"}};
				int w = CW - 60, y = cy;
				String nom = Arrays.stream(mus).filter(x -> x[0].equals(c.musique)).findFirst().orElse(mus[0])[1];
				bouton(g, t, "Musique : " + nom, CX, w, false, () -> {
					int i = 0;
					for (int k = 0; k < mus.length; k++) if (mus[k][0].equals(c.musique)) i = k;
					c.musique = mus[(i + 1) % mus.length][0]; sauver();
					if (Sons.joue()) Sons.jouer();
				});
				bouton(g, t, Sons.joue() ? "Stop" : "Lire", CX + w + 6, 54, Sons.joue(), () -> { if (Sons.joue()) Sons.couper(); else Sons.jouer(); });
				cy = y + 24;
				curseur(g, t, "Volume de la musique : " + (int) (c.volumeMusique * 100) + " %", c.volumeMusique, 0, 1, v -> c.volumeMusique = v);
				touche(g, t, "Ouvrir ce menu", Mirage.MENU);
				boutonLigne(g, t, "Modifier les touches…", false, () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options)));
			}
			case "avatar" -> {
				cycle(g, t, "Chapeau", CHAPEAUX, () -> c.chapeau, s -> c.chapeau = s);
				cycle(g, t, "Aura", AURAS, () -> c.aura, s -> c.aura = s);
				cycle(g, t, "Animation", ANIMATIONS, () -> c.animation, s -> c.animation = s);
				ligneInter(g, t, "Mode larp", c.modeLarp, () -> c.modeLarp ^= true);
				if (c.modeLarp) {
					libelle(g, "Voiture");
					int w = (CW - 12) / 3;
					for (int i = 0; i < VOITURES.length; i++) {
						String[] v = VOITURES[i];
						bouton(g, t, v[1], CX + i % 3 * (w + 6), w, v[0].equals(c.voiture), () -> { c.voiture = v[0]; sauver(); });
						if (i % 3 == 2) cy += 22;
					}
					cycle(g, t, "Tenue", TENUES, () -> c.tenue, s -> c.tenue = s);
				}
			}
			case "theme" -> {
				for (int i = 0; i < Theme.values().length; i++) {
					Theme x = Theme.values()[i];
					boolean entier = i == 0;
					int bx = entier || i % 2 == 1 ? CX : CX + demi + 8, bw = entier ? CW : demi;
					bouton(g, t, x.nom, bx, bw, x == t, () -> { c.theme = x.id; sauver(); statut = "Thème : " + x.nom; });
					Dessin.sprite(g, Dessin.DISQUE, bx + 6, cy + 6, 6, 6, x == t ? Theme.SUR_ACCENT : Theme.a(0xFF, x.accent));
					if (entier || i % 2 == 0) cy += 23;
				}
			}
			default -> {}
		}
	}

	private void touche(GuiGraphics g, Theme t, String nom, KeyMapping k) {
		Dessin.texte(g, nom, CX, cy + 2, .85f, GRIS, false);
		String s = k.isUnbound() ? "aucune" : k.getTranslatedKeyMessage().getString();
		int w = (int) Dessin.largeur(s, true, .85f) + 12;
		Dessin.carte(g, CX + CW - w, cy - 1, w, 14, Theme.a(0x90, t.carte), Theme.a(0x60, t.accent));
		Dessin.texte(g, s, CX + CW - w + 6, cy + 2.5f, .85f, TXT, true);
		cy += 18;
	}

	// ───────────────────────── Actions ─────────────────────────

	/** Accepte un identifiant ou un nom français approché. */
	private static String resoudre(String s) {
		if (s.isBlank()) return "";
		Item i = Apparences.objet(s);
		if (i == Items.AIR) { List<Item> l = Apparences.chercher(s, 1); if (l.isEmpty()) return ""; i = l.getFirst(); }
		return BuiltInRegistries.ITEM.getKey(i).toString();
	}

	private void ajouterEchange() {
		quitterChamp();
		if (de.isEmpty() || vers.isEmpty()) { statut = "Choisis les deux objets."; return; }
		double p = prix.isBlank() ? 0 : Texte.lire(prix);
		if (Double.isNaN(p)) { statut = "Prix illisible (ex. 685M)."; return; }
		Cfg.c.echanges.removeIf(e -> e.de.equals(de));
		Cfg.c.echanges.add(new Cfg.Echange(de, vers, p));
		sauver();
		statut = "Ajouté : " + Apparences.nom(de) + " → " + Apparences.nom(vers);
		de = vers = prix = "";
	}

	private static final String[][] COULEURS = {{"light_purple", "Rose"}, {"dark_purple", "Violet"}, {"red", "Rouge"}, {"gold", "Or"}, {"yellow", "Jaune"}, {"green", "Vert"}, {"aqua", "Cyan"}, {"blue", "Bleu"}, {"white", "Blanc"}};
	private static final String[][] GRADES = {{"camera", "Média"}, {"plus1", "+"}, {"plus2", "++"}, {"plus3", "+++"}, {"couronne", "Roi"}, {"etoile", "Étoile"}, {"texte", "Texte"}, {"aucun", "Aucun"}};
	private static final String[] RUBRIQUES = {"Stashs", "Bases", "Créateurs", "Perso"};
	private static int rubrique = -1;
	private static Kits.Kit kitVu;
	private static String kitNom = "";

	private static Kits.Kit kitApercu(String n) { if (kitVu == null || !n.equals(kitNom)) { kitVu = Kits.kit(n); kitNom = n; } return kitVu; }

	private void pile(GuiGraphics g, ItemStack p, int x, int y) {
		Apparences.brut = true;
		g.renderFakeItem(p, x, y);
		g.renderItemDecorations(font, p, x, y);
		Apparences.brut = false;
	}

	/** Constructions glissées sur la fenêtre du jeu. */
	@Override public void onFilesDrop(List<java.nio.file.Path> chemins) {
		List<String> l = Schemas.importer(chemins);
		if (l.isEmpty()) { statut = "Rien à ajouter : il faut un .litematic, .schem, .nbt ou .zip."; return; }
		listeFichiers = null;
		Cfg.c.fichier = l.getFirst();
		allerA("schema");
		rubrique = 3;
		sauver();
		statut = l.size() == 1 ? Schemas.titre(l.getFirst()) + " ajouté." : l.size() + " constructions ajoutées.";
	}

	private static final String[] PACKS_NOMS = {"Richesse", "Nether", "End"};
	private static final Object[][][] PACKS = {
		{{"cobblestone", "diamond_block", 225e3}, {"iron_ingot", "netherite_ingot", 18e6}, {"bread", "enchanted_golden_apple", 9e6}, {"stick", "totem_of_undying", 1.2e6}},
		{{"netherrack", "ancient_debris", 7.7e6}, {"gold_nugget", "netherite_scrap", 4.2e6}, {"iron_block", "netherite_block", 162e6}, {"bone_meal", "nether_star", 35e6}},
		{{"copper_chestplate", "elytra", 685e6}, {"string", "shulker_shell", 2.4e6}, {"egg", "dragon_egg", 12e9}, {"glass", "end_crystal", 6e3}}};

	/** Ajoute les remplacements du pack, en remplaçant ceux du même objet. */
	private void pack(int n) {
		quitterChamp();
		for (Object[] o : PACKS[n]) {
			String de = "minecraft:" + o[0];
			Cfg.c.echanges.removeIf(e -> e.de.equals(de));
			Cfg.c.echanges.add(new Cfg.Echange(de, "minecraft:" + o[1], ((Number) o[2]).doubleValue()));
		}
		Cfg.c.butin = true;
		sauver();
		statut = "Pack « " + PACKS_NOMS[n] + " » ajouté.";
	}

	private static final java.util.Map<String, Identifier> APERCUS = new java.util.HashMap<>();

	/** Image de la base choisie, ou null si elle n'en a pas (constructions ajoutées par le joueur). */
	private Identifier image(String f) {
		return APERCUS.computeIfAbsent(f, k -> {
			Identifier i = Mirage.id("textures/apercu/" + k.replaceAll("(?i)\\.(schem|litematic|nbt)$", "").toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_/.-]", "_") + ".png");
			return minecraft.getResourceManager().getResource(i).isPresent() ? i : null;
		});
	}

	/** Vignette de la base choisie, avec son nom et deux flèches pour passer d'une base à l'autre. */
	private void apercu(GuiGraphics g, Theme t) {
		Identifier i = image(Cfg.c.fichier);
		int h = i == null ? 26 : CW * 9 / 16, bas = cy + h;
		if (i != null) g.blit(RenderPipelines.GUI_TEXTURED, i, CX, cy, 0, 0, CW, h, 384, 216, 384, 216, 0xFFFFFFFF);
		else Dessin.carte(g, CX, cy, CW, h, 0x70000000, 0);
		if (i != null) g.fillGradient(CX, bas - 30, CX + CW, bas, 0x00000000, 0xD0000000);
		String nom = Schemas.titre(Cfg.c.fichier);
		Dessin.texte(g, nom, CX + CW / 2f - Dessin.largeur(nom, true, 1.1f) / 2f, bas - 17, 1.1f, 0xFFFFFFFF, true);
		cy = bas - 22;
		bouton(g, t, "<", CX + 4, 18, false, () -> autre(-1));
		bouton(g, t, ">", CX + CW - 22, 18, false, () -> autre(1));
		cy = bas + 6;
	}

	private void autre(int pas) {
		List<String> l = fichiers().stream().filter(n -> Schemas.rubrique(n) == Schemas.rubrique(Cfg.c.fichier)).toList();
		if (l.isEmpty()) return;
		Cfg.c.fichier = l.get(Math.floorMod(l.indexOf(Cfg.c.fichier) + pas, l.size()));
		sauver();
		Schemas.prechauffer();
	}

	private String mQui = "LoupTest", mCombien = "2.5B", rCouleur = "light_purple";
	private boolean rEnchante;
	private String pQui = "LoupTest", pCombien = "100M";
	private List<String> listeFichiers;
	private List<String> fichiers() { return listeFichiers != null ? listeFichiers : (listeFichiers = Schemas.fichiers()); }

	/** Gros bouton qui active le module si besoin et montre tout de suite son effet. */
	private void essai(GuiGraphics g, Theme t, String nom, boolean actif, Runnable activer, Runnable action) {
		boutonLigne(g, t, nom, true, () -> { quitterChamp(); if (!actif) { activer.run(); sauver(); } action.run(); });
		cy += 3;
	}

	private void fermerPuis(Runnable r) { onClose(); Simulation.plusTard(r); }

	private interface Deplacement { void faire() throws java.io.IOException; }

	private void bouger(Deplacement d) {
		if (!Schemas.posee()) { statut = "Affiche d'abord une base."; return; }
		try { d.faire(); } catch (java.io.IOException e) { statut = "Fichier illisible : " + e.getMessage(); }
	}

	private void placerSchema(boolean devant) {
		try {
			int n = Schemas.poser(minecraft.level, minecraft.player, Cfg.c.fichier, devant);
			Cfg.c.schema = true;
			sauver();
			statut = n + " blocs affichés.";
		} catch (Exception e) {
			Mirage.LOG.warn("Schematic illisible : {}", Cfg.c.fichier, e);
			statut = "Fichier illisible : " + e.getMessage();
		}
	}

	private void retoucher() {
		quitterChamp();
		var inv = minecraft.player.getInventory();
		ItemStack r = inv.getSelectedItem();
		if (r.isEmpty()) { statut = "Prends d'abord un objet en main."; return; }
		double n = Texte.lire(rNombre);
		ItemStack p = r.copyWithCount(Double.isNaN(n) ? r.getCount() : (int) Math.clamp(n, 1, 9999));
		if (!rNom.isBlank()) p.set(DataComponents.CUSTOM_NAME, Component.literal(rNom).withStyle(s -> s.withItalic(false).withColor(net.minecraft.ChatFormatting.getByName(rCouleur))));
		if (rEnchante) minecraft.level.registryAccess().lookup(net.minecraft.core.registries.Registries.ENCHANTMENT).ifPresent(l -> l.listElements().filter(e -> e.value().canEnchant(p) && !e.is(net.minecraft.tags.EnchantmentTags.CURSE)).forEach(e -> p.enchant(e, e.value().getMaxLevel())));
		if (rBrille) p.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		Fantomes.mettre(inv, inv.getSelectedSlot(), p);
		statut = "Retouche appliquée.";
	}

	// ───────────────────────── Avatar ─────────────────────────

	private static final String[][] CHAPEAUX = {{"aucun", "Aucun"}, {"couronne", "Couronne"}, {"dragon", "Dragon"}, {"citrouille", "Citrouille"}, {"tortue", "Tortue"}, {"diamant", "Diamant"}};
	private static final String[][] AURAS = {{"aucune", "Aucune"}, {"theme", "Lueur du thème"}, {"braise", "Braise"}, {"neant", "Néant"}, {"argent", "Orbite d'argent"}};
	private static final String[][] ANIMATIONS = {{"repos", "Repos"}, {"marche", "Marche"}, {"danse", "Danse"}, {"tour", "Tourner"}, {"salut", "Saluer"}};
	private static final String[][] VOITURES = {{"emeraude", "Émeraude"}, {"champagne", "Champagne"}, {"onyx", "Onyx"}, {"rosso", "Rosso"}, {"saphir", "Saphir"}, {"perle", "Perle"}};
	private static final int[] PEINTURES = {0xFF58E05A, 0xFFE7CF9B, 0xFF3A3A44, 0xFFE8303A, 0xFF3D7BFF, 0xFFF4F1EA};
	private static final String[][] TENUES = {{"minuit", "Costume minuit"}, {"ivoire", "Costume ivoire"}, {"bordeaux", "Velours bordeaux"}, {"aucune", "Aucune"}};

	private static ItemStack cuir(Item i, int c) { ItemStack p = new ItemStack(i); p.set(DataComponents.DYED_COLOR, new DyedItemColor(c)); return p; }

	private void aura(GuiGraphics g, Theme t, float cx, float cyy, boolean devant) {
		String a = Cfg.c.aura;
		if (a.equals("aucune")) return;
		float s = (Util.getMillis() - ouvert) / 1000f;
		int n = a.equals("argent") ? 7 : 16;
		for (int i = 0; i < n; i++) {
			double ang = s * (a.equals("argent") ? 1.3 : .9) + i * 2 * Math.PI / n, z = Math.sin(ang);
			if (z > 0 != devant) continue;
			float x = cx + (float) Math.cos(ang) * 42, y = cyy + (float) z * 9 + (float) Math.sin(s * 1.7 + i * 2.1) * 34, e = .8f + (float) z * .25f;
			if (a.equals("argent")) icone(g, i % 2 == 0 ? Items.EMERALD : Items.GOLD_INGOT, x - 6 * e, y - 6 * e, .72f * e);
			else {
				int c = a.equals("braise") ? (i % 2 == 0 ? 0xFF8A3A : 0xFFC24A) : a.equals("neant") ? (i % 2 == 0 ? 0x7B2BD6 : 0x1A0630) : t.accent, r = (int) (5 * e);
				Dessin.sprite(g, Dessin.DISQUE, x - r, y - r, r * 2, r * 2, Theme.a(0x38, c));
				Dessin.sprite(g, Dessin.DISQUE, x - r / 2f, y - r / 2f, r, r, Theme.a(0xD0, c));
			}
		}
	}

	private void avatar(GuiGraphics g, Theme t, int x, int y, int w, int h) {
		if (minecraft == null || minecraft.player == null) return;
		Cfg c = Cfg.c;
		float s = (Util.getMillis() - ouvert) / 1000f, cx = x + w / 2f, my0 = y + h / 2f;
		aura(g, t, cx, my0, false);
		if (!(InventoryScreen.extractRenderState(minecraft.player) instanceof AvatarRenderState e)) return;
		float regard = (float) Math.atan((cx - mx) / 90), vert = (float) Math.atan((my0 - 30 - my) / 90);
		e.bodyRot = 180 + regard * 25; e.yRot = regard * 22; e.xRot = -vert * 20;
		e.pose = net.minecraft.world.entity.Pose.STANDING;
		e.isCrouching = e.isFallFlying = e.isVisuallySwimming = e.isPassenger = false;
		e.swimAmount = 0; e.walkAnimationSpeed = 0; e.attackTime = 0; e.deathTime = 0; e.hasRedOverlay = false;
		e.ageInTicks = s * 20;
		switch (c.animation) {
			case "marche" -> { e.walkAnimationSpeed = .8f; e.walkAnimationPos = s * 9; }
			case "danse" -> { e.bodyRot += (float) Math.sin(s * 6) * 28; e.isCrouching = Math.sin(s * 12) > 0; e.walkAnimationSpeed = .5f; e.walkAnimationPos = s * 14; }
			case "tour" -> e.bodyRot = s * 110 % 360;
			case "salut" -> e.attackTime = s % 1.1f / 1.1f;
			default -> {}
		}
		switch (c.chapeau) {
			case "couronne" -> e.headEquipment = new ItemStack(Items.GOLDEN_HELMET);
			case "tortue" -> e.headEquipment = new ItemStack(Items.TURTLE_HELMET);
			case "diamant" -> e.headEquipment = new ItemStack(Items.DIAMOND_HELMET);
			case "dragon", "citrouille" -> {
				ItemStack p = new ItemStack(c.chapeau.equals("dragon") ? Items.DRAGON_HEAD : Items.CARVED_PUMPKIN);
				e.headEquipment = ItemStack.EMPTY;
				if (c.chapeau.equals("dragon")) e.wornHeadType = net.minecraft.world.level.block.SkullBlock.Types.DRAGON;
				else minecraft.getItemModelResolver().updateForLiving(e.headItem, p, net.minecraft.world.item.ItemDisplayContext.HEAD, minecraft.player);
			}
			default -> {}
		}
		if (c.modeLarp && !c.tenue.equals("aucune")) {
			int k = c.tenue.equals("minuit") ? 0x14182B : c.tenue.equals("ivoire") ? 0xEFE9DB : 0x5A1024;
			e.chestEquipment = cuir(Items.LEATHER_CHESTPLATE, k); e.legsEquipment = cuir(Items.LEATHER_LEGGINGS, k); e.feetEquipment = cuir(Items.LEATHER_BOOTS, 0x1A1412);
		}
		e.boundingBoxWidth /= e.scale; e.boundingBoxHeight /= e.scale; e.scale = 1;
		Quaternionf q = new Quaternionf().rotateZ((float) Math.PI), q2 = new Quaternionf().rotateX((float) Math.toRadians(vert * 12));
		q.mul(q2);
		int x0 = Math.round(ox + x * ech), y0 = Math.round(oy + y * ech), x1 = Math.round(ox + (x + w) * ech), y1 = Math.round(oy + (y + h) * ech);
		boolean dragon = c.chapeau.equals("dragon");
		g.submitEntityRenderState(e, (dragon ? 46 : 62) * ech, new Vector3f(0, 1.8f / 2 + (dragon ? .3f : .06f), 0), q, q2, x0, y0, x1, y1);
		if (c.modeLarp) {
			int i = 0;
			for (int k = 0; k < VOITURES.length; k++) if (VOITURES[k][0].equals(c.voiture)) i = k;
			g.nextStratum();
			int vw = w - 6, vh = vw * 160 / 400, vy = y + h - vh + 2;
			g.blit(RenderPipelines.GUI_TEXTURED, tex("voiture_corps"), x + 3, vy, 0, 0, vw, vh, 400, 160, 400, 160, PEINTURES[i]);
			g.blit(RenderPipelines.GUI_TEXTURED, tex("voiture_details"), x + 3, vy, 0, 0, vw, vh, 400, 160, 400, 160, 0xFFFFFFFF);
		}
		g.nextStratum();
		aura(g, t, cx, my0, true);
	}

	private static Identifier tex(String n) { return Mirage.id("textures/gui/" + n + ".png"); }
}
