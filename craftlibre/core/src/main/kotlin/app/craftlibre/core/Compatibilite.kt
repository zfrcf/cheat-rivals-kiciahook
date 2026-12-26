package app.craftlibre.core

/**
 * Ouvre un serveur à toutes les versions de Minecraft Java, avec la famille Via* (viaversion.com) :
 *  - ViaVersion laisse entrer les jeux plus récents que le serveur ;
 *  - ViaBackwards et ViaRewind laissent entrer les plus anciens, jusqu'à la 1.8.
 */
object Compatibilite {
    private val PLUGINS = listOf("viaversion", "viabackwards", "viarewind")

    /** Forge et NeoForge n'ont pas d'équivalent serveur ; de toute façon leurs mods imposent la même version à tous. */
    fun possible(loader: Loader) = loader in listOf(Loader.PAPER, Loader.PURPUR, Loader.FABRIC, Loader.QUILT)

    /**
     * Plus ancien jeu admis. Sur Fabric et Quilt, Fabric API pose dès l'entrée une question à laquelle
     * les jeux d'avant la 1.20.2 ne répondent pas : ils restent bloqués (constaté sur 26.4.1).
     */
    fun depuis(loader: Loader): String? = when {
        !possible(loader) -> null
        loader.dossierExtensions == "plugins" -> "1.8"
        else -> "1.21"
    }

    fun projets(loader: Loader): List<String> = when {
        !possible(loader) -> emptyList()
        loader.dossierExtensions == "plugins" -> PLUGINS
        else -> listOf("viafabric") + PLUGINS
    }

    /**
     * Installe ce qui existe pour cette version. Une pièce absente (ViaBackwards ne va pas sur un
     * serveur 1.8, par exemple) n'empêche pas les autres.
     */
    fun installer(m: Modrinth, loader: Loader, suivi: Suivi = {}): List<String> = projets(loader).flatMap { p ->
        try { m.installer(p, suivi) } catch (_: ErreurClaire) { emptyList() }
    }
}
