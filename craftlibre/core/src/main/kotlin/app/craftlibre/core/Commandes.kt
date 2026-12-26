package app.craftlibre.core

import org.json.JSONObject

/** Ce que l'appli doit demander avant d'envoyer la commande. */
sealed interface Champ {
    val cle: String
    val nom: String

    data class Joueur(override val cle: String, override val nom: String, val tous: Boolean = true) : Champ
    data class Texte(override val cle: String, override val nom: String, val exemple: String = "", val pseudo: Boolean = false, val facultatif: Boolean = false) : Champ
    data class Choix(override val cle: String, override val nom: String, val options: List<Pair<String, String>>) : Champ
    data class Nombre(override val cle: String, override val nom: String, val valeurs: List<Int>) : Champ
}

enum class Rayon(val nom: String) { MONDE("Monde"), JOUEURS("Joueurs"), REGLES("Règles du jeu"), SERVEUR("Serveur") }

data class Commande(
    val icone: String,
    val nom: String,
    val rayon: Rayon,
    val lignes: List<String>,
    val champs: List<Champ> = emptyList(),
    /** Demande une confirmation : l'effet ne s'annule pas. */
    val delicate: Boolean = false,
    /** La réponse est utile à lire : l'appli l'affiche. */
    val reponse: Boolean = false,
) {
    /** Remplace {cle} par les valeurs ; {cle!} donne un texte JSON entre guillemets. */
    fun composer(valeurs: Map<String, String>): List<String> = lignes.map { l ->
        valeurs.entries.fold(l) { t, (k, v) ->
            val propre = v.replace(Regex("[\\r\\n]+"), " ").trim()
            t.replace("{$k!}", JSONObject.quote(propre)).replace("{$k}", propre)
        }.trim()
    }
}

/** Les commandes à icônes, écrites comme l'attend la version du serveur. */
object Commandes {
    private val ouiNon = listOf("true" to "Oui", "false" to "Non")

    val objets = listOf(
        "diamond" to "Diamant", "netherite_ingot" to "Lingot de netherite", "iron_ingot" to "Lingot de fer", "gold_ingot" to "Lingot d'or",
        "emerald" to "Émeraude", "cooked_beef" to "Steak", "golden_apple" to "Pomme dorée", "enchanted_golden_apple" to "Pomme de Notch",
        "ender_pearl" to "Perle de l'Ender", "torch" to "Torche", "elytra" to "Élytres", "firework_rocket" to "Fusée",
        "totem_of_undying" to "Totem d'immortalité", "diamond_sword" to "Épée en diamant", "diamond_pickaxe" to "Pioche en diamant",
        "bow" to "Arc", "arrow" to "Flèche", "shield" to "Bouclier", "tnt" to "TNT", "experience_bottle" to "Fiole d'expérience",
        "oak_log" to "Bûche de chêne", "stone" to "Pierre", "glass" to "Verre", "chest" to "Coffre", "saddle" to "Selle", "name_tag" to "Étiquette",
    )
    private val effets = listOf(
        "speed" to "Vitesse", "strength" to "Force", "jump_boost" to "Sauts hauts", "regeneration" to "Régénération",
        "night_vision" to "Vision nocturne", "invisibility" to "Invisibilité", "fire_resistance" to "Résistance au feu",
        "water_breathing" to "Respiration sous l'eau", "resistance" to "Résistance", "slow_falling" to "Chute lente", "levitation" to "Lévitation",
    )

    fun pour(version: String, loader: Loader): List<Commande> {
        val v113 = comparerVersions(version, "1.13") >= 0
        // Depuis la 1.21.11, les règles du jeu ont des noms anglais complets.
        val regles2 = comparerVersions(version, "1.21.11") >= 0
        fun regle(ancien: String, neuf: String) = "gamerule " + (if (regles2) neuf else ancien) + " {valeur}"
        val joueur = Champ.Joueur("joueur", "Quel joueur ?")
        val unSeul = Champ.Joueur("joueur", "Quel joueur ?", tous = false)

        return buildList {
            fun monde(icone: String, nom: String, ligne: String, vararg c: Champ, delicate: Boolean = false) = add(Commande(icone, nom, Rayon.MONDE, listOf(ligne), c.toList(), delicate))
            fun joueurs(icone: String, nom: String, vararg lignes: String, champs: List<Champ>, delicate: Boolean = false) = add(Commande(icone, nom, Rayon.JOUEURS, lignes.toList(), champs, delicate))
            fun regles(icone: String, nom: String, ligne: String, question: String, options: List<Pair<String, String>> = ouiNon) = add(Commande(icone, nom, Rayon.REGLES, listOf(ligne), listOf(Champ.Choix("valeur", question, options))))
            fun serveur(icone: String, nom: String, ligne: String, vararg c: Champ, reponse: Boolean = false) = add(Commande(icone, nom, Rayon.SERVEUR, listOf(ligne), c.toList(), reponse = reponse))

            monde("soleil", "Jour", "time set day")
            monde("lune", "Nuit", "time set night")
            monde("eclaircie", "Beau temps", "weather clear")
            monde("pluie", "Pluie", "weather rain")
            monde("orage", "Orage", "weather thunder")
            monde("crane", "Difficulté", "difficulty {valeur}", Champ.Choix("valeur", "Quelle difficulté ?", listOf("peaceful" to "Paisible", "easy" to "Facile", "normal" to "Normale", "hard" to "Difficile")))
            monde("balai", "Objets au sol", if (v113) "kill @e[type=item]" else "kill @e[type=Item]", delicate = true)
            monde("bordure", "Bordure", "worldborder set {taille}", Champ.Nombre("taille", "Largeur du monde, en blocs", listOf(500, 1000, 2000, 5000, 10000, 30000)))

            joueurs("creatif", "Créatif", "gamemode creative {joueur}", champs = listOf(joueur))
            joueurs("pioche", "Survie", "gamemode survival {joueur}", champs = listOf(joueur))
            joueurs("oeil", "Spectateur", "gamemode spectator {joueur}", champs = listOf(joueur))
            joueurs("coffre", "Donner", "give {joueur} minecraft:{objet} {nombre}", champs = listOf(joueur, Champ.Nombre("nombre", "Combien ?", listOf(1, 8, 16, 32, 64)), Champ.Choix("objet", "Quel objet ?", objets)))
            if (v113) joueurs("coeur", "Soigner", "effect give {joueur} minecraft:instant_health 1 10 true", "effect give {joueur} minecraft:saturation 3 10 true", champs = listOf(joueur))
            else joueurs("coeur", "Soigner", "effect {joueur} minecraft:instant_health 1 10", "effect {joueur} minecraft:saturation 3 10", champs = listOf(joueur))
            joueurs("perle", "Téléporter", "tp {joueur} {cible}", champs = listOf(Champ.Joueur("joueur", "Qui déplacer ?"), Champ.Joueur("cible", "Vers quel joueur ?", tous = false)))
            joueurs("potion", "Effet", if (v113) "effect give {joueur} minecraft:{effet} {duree} 1" else "effect {joueur} minecraft:{effet} {duree} 1", champs = listOf(joueur, Champ.Choix("effet", "Quel effet ?", effets), Champ.Nombre("duree", "Combien de secondes ?", listOf(30, 60, 300, 600))))
            joueurs("lait", "Sans effet", if (v113) "effect clear {joueur}" else "effect {joueur} clear", champs = listOf(joueur))
            joueurs("xp", "Niveaux", if (v113) "experience add {joueur} {niveaux} levels" else "xp {niveaux}L {joueur}", champs = listOf(joueur, Champ.Nombre("niveaux", "Combien de niveaux ?", listOf(1, 5, 10, 30, 100))))
            if (v113) joueurs("eclair", "Foudre", "execute at {joueur} run summon minecraft:lightning_bolt ~ ~ ~", champs = listOf(joueur))
            joueurs("poubelle", "Vider le sac", "clear {joueur}", champs = listOf(joueur), delicate = true)
            joueurs("couronne", "Nommer chef", "op {joueur}", champs = listOf(unSeul))
            joueurs("couronne_barree", "Retirer chef", "deop {joueur}", champs = listOf(unSeul))
            joueurs("botte", "Expulser", "kick {joueur} {raison}", champs = listOf(unSeul, Champ.Texte("raison", "Raison (facultatif)", "À plus tard", facultatif = true)))
            joueurs("marteau", "Bannir", "ban {joueur} {raison}", champs = listOf(unSeul, Champ.Texte("raison", "Raison (facultatif)", "", facultatif = true)), delicate = true)
            joueurs("porte", "Débannir", "pardon {pseudo}", champs = listOf(Champ.Texte("pseudo", "Pseudo à débannir", "Steve", pseudo = true)))

            regles("sac", "Garder le sac", regle("keepInventory", "keep_inventory"), "Garder ses objets à la mort ?")
            regles("bombe", "Casse", regle("mobGriefing", "mob_griefing"), "Les monstres peuvent casser des blocs ?")
            regles("horloge", "Cycle du jour", regle("doDaylightCycle", "advance_time"), "Le temps passe normalement ?")
            regles("nuage", "Météo", regle("doWeatherCycle", "advance_weather"), "La météo change toute seule ?")
            if (comparerVersions(version, "1.17") >= 0) regles("lit", "Dormir", regle("playersSleepingPercentage", "players_sleeping_percentage"), "Qui doit dormir pour passer la nuit ?", listOf("0" to "Un seul joueur", "50" to "La moitié", "100" to "Tout le monde"))
            if (regles2) regles("epee", "Combats", "gamerule pvp {valeur}", "Les joueurs peuvent se battre entre eux ?")
            regles("cadenas", "Liste blanche", "whitelist {valeur}", "Réserver le serveur aux invités ?", listOf("on" to "Oui", "off" to "Non"))
            add(Commande("lettre", "Inviter", Rayon.REGLES, listOf("whitelist add {pseudo}"), listOf(Champ.Texte("pseudo", "Pseudo à inviter", "Steve", pseudo = true))))

            if (Passerelle.possible(loader, version)) add(Commande("telephone", "Inviter Switch", Rayon.REGLES, listOf("fwhitelist add {pseudo}"), listOf(Champ.Texte("pseudo", "Pseudo Xbox à inviter", "Steve", pseudo = false))))

            serveur("megaphone", "Annonce", "say {texte}", Champ.Texte("texte", "Message à tous", "On se retrouve au village !"))
            serveur("titre", "Grand titre", "title @a title {\"text\":{texte!}}", Champ.Texte("texte", "Titre affiché en grand", "Bienvenue"))
            serveur("disquette", "Enregistrer", "save-all")
            serveur("tetes", "Qui est là ?", "list", reponse = true)
            serveur("graine", "Graine", "seed", reponse = true)
            if (loader.dossierExtensions == "plugins") serveur("jauge", "Fluidité", "tps", reponse = true)
            else if (comparerVersions(version, "1.20.3") >= 0) serveur("jauge", "Fluidité", "tick query", reponse = true)
        }
    }
}
