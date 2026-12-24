package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class Sons {
	private static SoundInstance musique;
	private static String enCours;

	private Sons() {}

	public static void clic() {
		if (Cfg.c.son.equals("aucun") || Cfg.c.volumeSon <= 0) return;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Mirage.id(Cfg.c.son)), 1, (float) Cfg.c.volumeSon));
	}

	public static boolean joue() { return musique != null; }

	public static void jouer() {
		couper();
		enCours = Cfg.c.musique;
		musique = new SimpleSoundInstance(Mirage.id(enCours), SoundSource.UI, (float) Cfg.c.volumeMusique, 1, SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
		Minecraft.getInstance().getSoundManager().play(musique);
	}

	public static void couper() {
		if (musique != null) Minecraft.getInstance().getSoundManager().stop(musique);
		musique = null;
	}
}
