package fr.antoine.mirage;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Petites icônes de la police du mod. Le caractère d'origine reste lisible si la police manque ou si on copie le chat. */
public final class Icones {
	private static final FontDescription POLICE = new FontDescription.Resource(Mirage.id("icones"));
	public static final String DOLLAR = "$", ETOILE = "★", EPEE = "🗡", CRANE = "☠", HORLOGE = "⌚", CAMERA = "🎥", COURONNE = "👑", PLUS = "+", ECLAT = "❖";
	public static final int VERT = 0x12FC06, VIOLET = 0xA000FC, ROUGE = 0xFC1010, ORANGE = 0xFC7E00, JAUNE = 0xFCFC32, ROSE = 0xEA00BA, BLEU = 0x18A8FC, MENTHE = 0x12FC78, OR = 0xFFC83C;

	private Icones() {}

	public static MutableComponent icone(String c, int couleur) {
		return Component.literal(c).withStyle(Style.EMPTY.withFont(POLICE).withColor(couleur).withItalic(false));
	}

	/** Une icône suivie d'un texte, chacun dans sa police. */
	public static MutableComponent avec(String c, int couleur, String texte) {
		return Component.empty().append(icone(c, couleur)).append(Component.literal(" " + texte));
	}
}
