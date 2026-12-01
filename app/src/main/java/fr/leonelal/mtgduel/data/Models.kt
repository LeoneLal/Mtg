package fr.leonelal.mtgduel.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Un joueur. Le duel à deux reste le cas courant, mais la liste peut accueillir
 * autant de joueurs que nécessaire pour les parties multijoueurs.
 */
@Serializable
data class Player(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    /** Date de dernière modification, en millis : arbitre la fusion entre appareils. */
    val updatedAt: Long = 0L,
    /**
     * Joueur de passage. Il participe aux parties comme les autres, mais reste à l'écart
     * de votre suivi : ni dans le tableau de score, ni dans les statistiques par joueur,
     * et ses decks sont rangés à part.
     */
    val guest: Boolean = false,
    /** Pierre tombale : voir [Deck.deleted]. */
    val deleted: Boolean = false
)

/** Un deck utilisé par l'un des joueurs (ou partagé). */
@Serializable
data class Deck(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    /** Propriétaire du deck, ou null si le deck est commun aux deux joueurs. */
    val ownerId: String? = null,
    /** Codes de couleurs : W, U, B, R, G, C. */
    val colors: List<String> = emptyList(),
    val note: String = "",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Date de dernière modification, en millis : arbitre la fusion entre appareils. */
    val updatedAt: Long = createdAt,
    /**
     * Pierre tombale : un deck supprimé est conservé marqué comme tel, sinon l'autre
     * téléphone le réinjecterait à la synchronisation suivante.
     */
    val deleted: Boolean = false
)

/** Ce qu'un joueur a fait dans une partie donnée. */
@Serializable
data class GameSide(
    val playerId: String,
    val deckId: String,
    /** Points de vie restants au moment où la partie s'est terminée. */
    val lifeRemaining: Int
)

/** Une partie jouée. */
@Serializable
data class Game(
    val id: String = UUID.randomUUID().toString(),
    val playedAt: Long,
    val format: String = Formats.COMMANDER,
    val startingLife: Int = 40,
    /** Joueur qui a commencé la partie. */
    val firstPlayerId: String,
    val winnerId: String,
    /** Toujours deux entrées : une par joueur. */
    val sides: List<GameSide>,
    val endReason: String = EndReasons.DAMAGE,
    val turns: Int? = null,
    val notes: String = "",
    /** Date de dernière modification, en millis : arbitre la fusion entre appareils. */
    val updatedAt: Long = playedAt,
    /** Pierre tombale : voir [Deck.deleted]. */
    val deleted: Boolean = false
) {
    fun sideOf(playerId: String): GameSide? = sides.firstOrNull { it.playerId == playerId }

    val loserId: String?
        get() = sides.firstOrNull { it.playerId != winnerId }?.playerId

    val winnerSide: GameSide?
        get() = sideOf(winnerId)

    val loserSide: GameSide?
        get() = sides.firstOrNull { it.playerId != winnerId }

    /** PV restants du perdant : l'information clé du suivi. */
    val loserLifeRemaining: Int?
        get() = loserSide?.lifeRemaining

    fun deckIdOf(playerId: String): String? = sideOf(playerId)?.deckId

    fun involvesDeck(deckId: String): Boolean = sides.any { it.deckId == deckId }

    val isValid: Boolean
        get() = sides.size >= 2 &&
            sides.map { it.playerId }.toSet().size == sides.size &&
            sides.any { it.playerId == winnerId }

    /** Le vainqueur d'abord, puis les autres : l'ordre d'affichage d'une partie. */
    val sidesOrdered: List<GameSide>
        get() = sides.sortedByDescending { it.playerId == winnerId }

    /** Les perdants, dans l'ordre de la saisie. */
    val loserSides: List<GameSide>
        get() = sides.filterNot { it.playerId == winnerId }

    val isMultiplayer: Boolean
        get() = sides.size > 2
}

object Formats {
    const val COMMANDER = "Commander"
    const val STANDARD = "Standard"
    const val LIMITED = "Limité"
    const val OTHER = "Autre"

    /** Points de vie de départ habituels par format. */
    val defaults: List<Pair<String, Int>> = listOf(
        COMMANDER to 40,
        STANDARD to 20,
        LIMITED to 20,
        OTHER to 20
    )

    fun startingLifeFor(format: String): Int =
        defaults.firstOrNull { it.first == format }?.second ?: 20
}

object EndReasons {
    const val DAMAGE = "DAMAGE"
    const val CONCEDE = "CONCEDE"
    const val DECK_OUT = "DECK_OUT"
    const val POISON = "POISON"
    const val COMMANDER_DAMAGE = "COMMANDER_DAMAGE"
    const val ALT_WIN = "ALT_WIN"
    const val OTHER = "OTHER"

    val all: List<Pair<String, String>> = listOf(
        DAMAGE to "Dégâts",
        COMMANDER_DAMAGE to "Dégâts de commandant",
        POISON to "Poison",
        DECK_OUT to "Plus de cartes",
        CONCEDE to "Abandon",
        ALT_WIN to "Victoire alternative",
        OTHER to "Autre"
    )

    fun label(code: String): String = all.firstOrNull { it.first == code }?.second ?: "Autre"
}

object MtgColors {
    /** code -> (libellé, couleur d'affichage) */
    val all: List<Triple<String, String, Long>> = listOf(
        Triple("W", "Blanc", 0xFFF4EFD6),
        Triple("U", "Bleu", 0xFF9FD3F0),
        Triple("B", "Noir", 0xFF9C8FA6),
        Triple("R", "Rouge", 0xFFEFA08A),
        Triple("G", "Vert", 0xFF9FD0A8),
        Triple("C", "Incolore", 0xFFC9C9C9)
    )

    fun label(code: String): String = all.firstOrNull { it.first == code }?.second ?: code
    fun tint(code: String): Long = all.firstOrNull { it.first == code }?.third ?: 0xFFC9C9C9
}

/** L'intégralité des données de l'application, sérialisée dans un seul fichier JSON. */
@Serializable
data class AppState(
    val schemaVersion: Int = 2,
    @SerialName("players") val allPlayers: List<Player> = defaultPlayers,
    @SerialName("decks") val allDecks: List<Deck> = emptyList(),
    @SerialName("games") val allGames: List<Game> = emptyList(),
    // Section « Autres jeux », indépendante de Magic.
    @SerialName("customGames") val allCustomGames: List<CustomGame> = emptyList(),
    @SerialName("customMatches") val allCustomMatches: List<CustomMatch> = emptyList()
) {
    /** Joueurs actifs, dans l'ordre d'ajout. */
    val players: List<Player> get() = allPlayers.filterNot { it.deleted }

    /** Les joueurs du foyer : ceux dont on suit vraiment les résultats. */
    val regulars: List<Player> get() = players.filterNot { it.guest }

    /** Les joueurs de passage. */
    val guests: List<Player> get() = players.filter { it.guest }

    /** Ordre de proposition : les réguliers d'abord, les invités ensuite. */
    val playersOrdered: List<Player> get() = regulars + guests

    /** Les deux premiers joueurs réguliers : le duel reste le cas par défaut à la saisie. */
    val playerOne: Player get() = regulars.getOrElse(0) { defaultPlayers[0] }
    val playerTwo: Player get() = regulars.getOrElse(1) { defaultPlayers[1] }

    /** Un deck appartenant à un invité est rangé à part. */
    fun deckBelongsToGuest(deck: Deck): Boolean =
        deck.ownerId != null && player(deck.ownerId)?.guest == true

    /** Decks visibles : tout sauf les pierres tombales. */
    val decks: List<Deck> get() = allDecks.filterNot { it.deleted }

    /** Parties visibles : tout sauf les pierres tombales, et seulement les parties cohérentes. */
    val games: List<Game> get() = allGames.filter { !it.deleted && it.isValid }

    /** Résout aussi les joueurs retirés, pour que les anciennes parties restent lisibles. */
    fun playerName(id: String?): String =
        allPlayers.firstOrNull { it.id == id }?.name ?: "Joueur inconnu"

    fun player(id: String?): Player? = allPlayers.firstOrNull { it.id == id }

    fun deck(id: String?): Deck? = allDecks.firstOrNull { it.id == id }

    fun deckName(id: String?): String = deck(id)?.name ?: "Deck supprimé"

    /**
     * Decks proposés à un joueur : tous les decks actifs, les siens (puis les decks
     * communs) en tête de liste, pour ne jamais bloquer une saisie si vous échangez
     * vos decks le temps d'une partie.
     */
    fun decksFor(playerId: String, includeArchived: Boolean = false): List<Deck> =
        decks.filter { includeArchived || !it.archived }
            .sortedWith(
                compareBy<Deck>(
                    { if (it.ownerId == playerId) 0 else if (it.ownerId == null) 1 else 2 },
                    { it.name.lowercase() }
                )
            )

    val gamesNewestFirst: List<Game>
        get() = games.sortedByDescending { it.playedAt }

    // ------------------------------------------------------------ autres jeux

    /** Jeux créés, hors pierres tombales, par ordre alphabétique. */
    val customGames: List<CustomGame>
        get() = allCustomGames.filterNot { it.deleted }.sortedBy { it.name.lowercase() }

    /** Parties des autres jeux : hors pierres tombales et hors saisies incohérentes. */
    val customMatches: List<CustomMatch>
        get() = allCustomMatches.filter { !it.deleted && it.isValid }

    fun customGame(id: String?): CustomGame? = allCustomGames.firstOrNull { it.id == id }

    fun matchesOf(gameId: String): List<CustomMatch> =
        customMatches.filter { it.gameId == gameId }.sortedByDescending { it.playedAt }

    companion object {
        val defaultPlayers = listOf(
            Player("p1", "Moi"),
            Player("p2", "Mon copain")
        )
    }
}
