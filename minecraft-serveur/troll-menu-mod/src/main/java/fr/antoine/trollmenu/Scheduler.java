package fr.antoine.trollmenu;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Petit planificateur basé sur les ticks serveur.
 * Une tâche « nettoyage » est TOUJOURS exécutée : à son heure, ou plus tôt si on annule
 * les trolls du joueur, s'il se déconnecte, ou si le serveur s'arrête (blocs remis, mobs retirés…).
 */
public final class Scheduler {
	private record Task(UUID target, long runAt, Runnable action, boolean cleanup) {}

	private final List<Task> tasks = new ArrayList<>();
	private long tick;

	public void later(UUID target, int delayTicks, Runnable action) {
		tasks.add(new Task(target, tick + Math.max(1, delayTicks), action, false));
	}

	public void cleanup(UUID target, int delayTicks, Runnable action) {
		tasks.add(new Task(target, tick + Math.max(1, delayTicks), action, true));
	}

	/** Répète une action toutes les {@code every} ticks, {@code times} fois. */
	public void repeat(UUID target, int every, int times, Runnable action) {
		for (int i = 0; i < times; i++) later(target, 1 + i * every, action);
	}

	public void tick() {
		tick++;
		List<Task> due = new ArrayList<>();
		for (Iterator<Task> it = tasks.iterator(); it.hasNext(); ) {
			Task t = it.next();
			if (t.runAt <= tick) { due.add(t); it.remove(); }
		}
		for (Task t : due) safeRun(t.action);
	}

	/** Annule tout pour un joueur : les nettoyages sont exécutés tout de suite. */
	public int stop(UUID target) {
		List<Task> mine = new ArrayList<>();
		for (Iterator<Task> it = tasks.iterator(); it.hasNext(); ) {
			Task t = it.next();
			if (t.target.equals(target)) { mine.add(t); it.remove(); }
		}
		for (Task t : mine) if (t.cleanup) safeRun(t.action);
		return mine.size();
	}

	public void stopAll() {
		List<Task> all = new ArrayList<>(tasks);
		tasks.clear();
		for (Task t : all) if (t.cleanup) safeRun(t.action);
	}

	private static void safeRun(Runnable r) {
		try { r.run(); } catch (Exception e) { TrollMenu.LOGGER.warn("Tâche troll en erreur", e); }
	}
}
