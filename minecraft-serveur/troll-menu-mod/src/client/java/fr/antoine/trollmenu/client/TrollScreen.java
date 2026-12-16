package fr.antoine.trollmenu.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.antoine.trollmenu.TrollCatalog;
import fr.antoine.trollmenu.TrollMenu;
import fr.antoine.trollmenu.TrollNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Le menu F10 : joueurs à gauche, trolls par catégorie à droite. */
public class TrollScreen extends Screen {
	// Couleurs (ARGB)
	private static final int BG = 0xE0101218, PANEL = 0xFF1B1E27, PANEL_2 = 0xFF242836, BORDER = 0xFF3A3F55;
	private static final int ACCENT = 0xFFB86BFF, TEXT = 0xFFEDEDF2, MUTED = 0xFF9096AA, GOOD = 0xFF5BE38A, BAD = 0xFFFF5D5D;
	private static final int JAVA = 0xFFE89A3C, BEDROCK = 0xFF4FC3F7;

	// Mémorisés entre deux ouvertures
	private static UUID selected;
	private static TrollCatalog.Category tab; // null = Tous

	private final Map<String, ItemStack> icons = new HashMap<>();
	private EditBox search;
	private int x0, y0, w, h, leftW;
	private int playerScroll, tileScroll;
	private String flashId;
	private long flashTime;

	// Zones cliquables recalculées à chaque image
	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
	}
	private final List<Hit> hits = new ArrayList<>();

	public TrollScreen() {
		super(Component.literal("Menu Troll"));
	}

	@Override
	protected void init() {
		w = Math.min(width - 16, 540);
		h = Math.min(height - 16, 310);
		x0 = (width - w) / 2;
		y0 = (height - h) / 2;
		leftW = Math.max(110, Math.min(150, w / 3));
		String old = search == null ? "" : search.getValue();
		search = new EditBox(font, x0 + 8, y0 + 28, leftW - 8, 16, Component.literal("Rechercher"));
		search.setHint(Component.literal("Rechercher un joueur…").withStyle(s -> s.withColor(MUTED)));
		search.setMaxLength(32);
		search.setValue(old);
		search.setResponder(s -> playerScroll = 0);
		addRenderableWidget(search);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	// ───────────────────────── Données ─────────────────────────

	private List<PlayerInfo> players() {
		List<PlayerInfo> list = new ArrayList<>();
		if (minecraft == null || minecraft.getConnection() == null) return list;
		String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT).trim();
		for (PlayerInfo p : minecraft.getConnection().getOnlinePlayers()) {
			if (q.isEmpty() || p.getProfile().name().toLowerCase(Locale.ROOT).contains(q)) list.add(p);
		}
		list.sort(Comparator.comparing(p -> p.getProfile().name().toLowerCase(Locale.ROOT)));
		return list;
	}

	private PlayerInfo selectedInfo() {
		if (selected == null || minecraft == null || minecraft.getConnection() == null) return null;
		return minecraft.getConnection().getPlayerInfo(selected);
	}

	private List<TrollCatalog.Entry> visibleTrolls() {
		List<TrollCatalog.Entry> list = new ArrayList<>();
		for (TrollCatalog.Entry e : TrollCatalog.ALL) if (tab == null || e.category() == tab) list.add(e);
		return list;
	}

	private ItemStack icon(String id) {
		return icons.computeIfAbsent(id, k -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(k))));
	}

	private void send(String trollId) {
		if (selected == null) return;
		ClientPlayNetworking.send(new TrollNet.Request(trollId, selected));
		flashId = trollId;
		flashTime = System.currentTimeMillis();
	}

	// ───────────────────────── Rendu ─────────────────────────

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		hits.clear();
		PlayerInfo target = selectedInfo();
		if (target == null) selected = null;

		// Cadre
		g.fill(x0 - 1, y0 - 1, x0 + w + 1, y0 + h + 1, BORDER);
		g.fill(x0, y0, x0 + w, y0 + h, BG);
		g.fill(x0, y0, x0 + w, y0 + 22, PANEL);
		g.fill(x0, y0 + 22, x0 + w, y0 + 23, ACCENT);
		g.text(font, "☠ Menu Troll", x0 + 8, y0 + 7, ACCENT, true);
		String targetLabel = target == null ? "Aucune cible" : "Cible : " + target.getProfile().name();
		g.text(font, targetLabel, x0 + w - 8 - font.width(targetLabel), y0 + 7, target == null ? MUTED : TEXT, true);

		drawPlayers(g, mx, my);
		drawTrolls(g, mx, my, target);
		drawFooter(g, mx, my, target);

		super.extractRenderState(g, mx, my, delta); // champ de recherche
	}

	private void drawPlayers(GuiGraphicsExtractor g, int mx, int my) {
		int lx = x0 + 6, ly = y0 + 48, lw = leftW - 4, lh = h - 48 - 30;
		g.fill(lx, ly, lx + lw, ly + lh, PANEL);
		List<PlayerInfo> list = players();
		int rowH = 18, visible = lh / rowH;
		playerScroll = Math.max(0, Math.min(playerScroll, Math.max(0, list.size() - visible)));
		if (list.isEmpty()) {
			g.text(font, "Aucun joueur", lx + 6, ly + 6, MUTED, false);
			return;
		}
		g.enableScissor(lx, ly, lx + lw, ly + lh);
		String me = minecraft != null && minecraft.player != null ? minecraft.player.getGameProfile().name() : "";
		for (int i = playerScroll; i < list.size() && i < playerScroll + visible; i++) {
			PlayerInfo p = list.get(i);
			int ry = ly + (i - playerScroll) * rowH;
			UUID id = p.getProfile().id();
			boolean sel = id.equals(selected);
			boolean hover = mx >= lx && mx < lx + lw && my >= ry && my < ry + rowH;
			if (sel) g.fill(lx, ry, lx + lw, ry + rowH, 0xFF3A2A55);
			else if (hover) g.fill(lx, ry, lx + lw, ry + rowH, PANEL_2);
			if (sel) g.fill(lx, ry, lx + 2, ry + rowH, ACCENT);
			PlayerFaceExtractor.extractRenderState(g, p.getSkin(), lx + 5, ry + 3, 12);
			boolean bedrock = TrollMenu.isBedrock(id);
			String badge = bedrock ? "BE" : "JE";
			int badgeW = font.width(badge) + 4;
			String name = p.getProfile().name() + (p.getProfile().name().equals(me) ? " (toi)" : "");
			name = font.plainSubstrByWidth(name, lw - 24 - badgeW - 6);
			g.text(font, name, lx + 21, ry + 5, sel ? TEXT : 0xFFD0D3DE, false);
			int bx = lx + lw - badgeW - 4;
			g.fill(bx, ry + 4, bx + badgeW, ry + 14, bedrock ? 0x664FC3F7 : 0x66E89A3C);
			g.text(font, badge, bx + 2, ry + 5, bedrock ? BEDROCK : JAVA, false);
			if (hover) g.setTooltipForNextFrame(font, Component.literal(bedrock ? "Joueur Bedrock (Switch / mobile / console)" : "Joueur Java (PC)"), mx, my);
			hits.add(new Hit(lx, ry, lw, rowH, () -> selected = id));
		}
		g.disableScissor();
		if (list.size() > visible) drawScrollbar(g, lx + lw - 2, ly, lh, playerScroll, list.size(), visible);
	}

	private void drawTrolls(GuiGraphicsExtractor g, int mx, int my, PlayerInfo target) {
		int rx = x0 + leftW + 10, rw = x0 + w - 6 - rx;
		// Onglets (passent à la ligne si l'écran est étroit)
		int tx = rx, ty = y0 + 28;
		List<TrollCatalog.Category> tabs = new ArrayList<>();
		tabs.add(null);
		tabs.addAll(List.of(TrollCatalog.Category.values()));
		for (TrollCatalog.Category c : tabs) {
			String label = c == null ? "Tous" : c.label;
			int tw = font.width(label) + 10;
			if (tx + tw > rx + rw) { tx = rx; ty += 16; }
			boolean active = c == tab;
			boolean hover = mx >= tx && mx < tx + tw && my >= ty && my < ty + 14;
			g.fill(tx, ty, tx + tw, ty + 14, active ? ACCENT : (hover ? PANEL_2 : PANEL));
			g.text(font, label, tx + 5, ty + 3, active ? 0xFF14101C : TEXT, false);
			final TrollCatalog.Category cc = c;
			hits.add(new Hit(tx, ty, tw, 14, () -> { tab = cc; tileScroll = 0; }));
			tx += tw + 3;
		}

		int gy = ty + 20, gh = y0 + h - 30 - gy;
		List<TrollCatalog.Entry> trolls = visibleTrolls();
		int cols = Math.max(1, rw / 120), gap = 4;
		int tileW = (rw - gap * (cols - 1)) / cols, tileH = 24;
		int rowsVisible = Math.max(1, (gh + gap) / (tileH + gap));
		int rows = (trolls.size() + cols - 1) / cols;
		tileScroll = Math.max(0, Math.min(tileScroll, Math.max(0, rows - rowsVisible)));
		boolean targetBedrock = target != null && TrollMenu.isBedrock(target.getProfile().id());

		g.enableScissor(rx, gy, rx + rw, gy + gh);
		for (int i = 0; i < trolls.size(); i++) {
			int row = i / cols - tileScroll, col = i % cols;
			if (row < 0 || row >= rowsVisible) continue;
			TrollCatalog.Entry e = trolls.get(i);
			int x = rx + col * (tileW + gap), y = gy + row * (tileH + gap);
			boolean disabled = target == null || (e.javaOnly() && targetBedrock);
			boolean hover = mx >= x && mx < x + tileW && my >= y && my < y + tileH && my < gy + gh;
			boolean flash = e.id().equals(flashId) && System.currentTimeMillis() - flashTime < 300;
			int bg = flash ? 0xFF5A3A8A : (hover && !disabled ? 0xFF2F3447 : PANEL);
			g.fill(x, y, x + tileW, y + tileH, bg);
			g.fill(x, y, x + 2, y + tileH, disabled ? BORDER : categoryColor(e.category()));
			g.item(icon(e.icon()), x + 5, y + 4);
			String name = font.plainSubstrByWidth(e.name(), tileW - 30);
			g.text(font, name, x + 25, y + 8, disabled ? 0xFF5E6375 : TEXT, false);
			if (disabled) g.fill(x, y, x + tileW, y + tileH, 0x55000000);
			if (hover) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal(e.name()).withStyle(s -> s.withBold(true).withColor(categoryColor(e.category()) & 0xFFFFFF)));
				tip.add(Component.literal(e.description()).withStyle(s -> s.withColor(0xCCCCCC)));
				if (e.javaOnly()) tip.add(Component.literal("Java uniquement (pas sur Switch)").withStyle(s -> s.withColor(0xE89A3C)));
				if (target == null) tip.add(Component.literal("Choisis d'abord un joueur à gauche").withStyle(s -> s.withColor(0xFF5D5D)));
				g.setComponentTooltipForNextFrame(font, tip, mx, my);
			}
			if (!disabled && my < gy + gh) hits.add(new Hit(x, y, tileW, tileH, () -> send(e.id())));
		}
		g.disableScissor();
		if (rows > rowsVisible) drawScrollbar(g, rx + rw - 2, gy, gh, tileScroll, rows, rowsVisible);
		if (target == null) {
			String hint = "← Choisis un joueur pour le troller";
			g.text(font, hint, rx + (rw - font.width(hint)) / 2, gy + gh - 12, MUTED, false);
		}
	}

	private void drawFooter(GuiGraphicsExtractor g, int mx, int my, PlayerInfo target) {
		int fy = y0 + h - 24;
		g.fill(x0, fy - 3, x0 + w, fy - 2, BORDER);
		// Boutons à droite
		int bx = x0 + w - 8;
		bx = button(g, mx, my, bx, fy, "Tout arrêter", 0xFF7A2630, target != null, () -> send(TrollCatalog.STOP_ID));
		bx = button(g, mx, my, bx - 4, fy, "Au hasard", 0xFF3C2F66, target != null, () -> {
			boolean be = TrollMenu.isBedrock(selected);
			List<TrollCatalog.Entry> pool = new ArrayList<>();
			for (TrollCatalog.Entry e : visibleTrolls()) if (!(e.javaOnly() && be)) pool.add(e);
			if (!pool.isEmpty()) send(pool.get((int) (Math.random() * pool.size())).id());
		});
		// Retour du serveur à gauche
		long age = System.currentTimeMillis() - TrollMenuClient.lastFeedbackTime;
		String msg;
		int color;
		if (!TrollMenuClient.lastFeedback.isEmpty() && age < 5000) {
			msg = (TrollMenuClient.lastFeedbackOk ? "✔ " : "✖ ") + TrollMenuClient.lastFeedback;
			color = TrollMenuClient.lastFeedbackOk ? GOOD : BAD;
		} else {
			msg = "F10 / Échap : fermer";
			color = MUTED;
		}
		g.text(font, font.plainSubstrByWidth(msg, bx - x0 - 16), x0 + 8, fy + 5, color, false);
	}

	/** Bouton dessiné aligné à droite ; renvoie la nouvelle position gauche. */
	private int button(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, int color, boolean enabled, Runnable action) {
		int bw = font.width(label) + 14, x = right - bw;
		boolean hover = enabled && mx >= x && mx < right && my >= y && my < y + 18;
		g.fill(x, y, right, y + 18, enabled ? (hover ? brighten(color) : color) : PANEL);
		g.text(font, label, x + 7, y + 5, enabled ? TEXT : 0xFF5E6375, false);
		if (enabled) hits.add(new Hit(x, y, bw, 18, action));
		return x;
	}

	private void drawScrollbar(GuiGraphicsExtractor g, int x, int y, int h, int pos, int total, int visible) {
		g.fill(x, y, x + 2, y + h, PANEL_2);
		int bh = Math.max(10, h * visible / total);
		int by = y + (h - bh) * pos / Math.max(1, total - visible);
		g.fill(x, by, x + 2, by + bh, ACCENT);
	}

	private static int categoryColor(TrollCatalog.Category c) {
		return switch (c) {
			case MOUVEMENT -> 0xFF4FC3F7;
			case EFFETS -> 0xFF9CCC65;
			case PEUR -> 0xFFFF7043;
			case MONDE -> 0xFFFFCA28;
			case ECRAN -> 0xFFB86BFF;
		};
	}

	private static int brighten(int c) {
		int r = Math.min(255, ((c >> 16) & 0xFF) + 30), gg = Math.min(255, ((c >> 8) & 0xFF) + 30), b = Math.min(255, (c & 0xFF) + 30);
		return 0xFF000000 | (r << 16) | (gg << 8) | b;
	}

	// ───────────────────────── Entrées ─────────────────────────

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (hit.in(event.x(), event.y())) {
				hit.action.run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		int step = dy > 0 ? -1 : 1;
		if (mx < x0 + leftW + 4) playerScroll += step;
		else tileScroll += step;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (TrollMenuClient.OPEN_KEY.matches(event) && (search == null || !search.isFocused())) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}
}
