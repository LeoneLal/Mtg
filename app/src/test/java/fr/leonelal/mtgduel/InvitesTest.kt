package fr.leonelal.mtgduel

import fr.leonelal.mtgduel.data.AppState
import fr.leonelal.mtgduel.data.Deck
import fr.leonelal.mtgduel.data.Player
import fr.leonelal.mtgduel.data.SyncMerge
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

/** Un invité joue comme les autres, mais reste hors du suivi du foyer. */
class InvitesTest {

    private val leo = Player("p1", "Léo", 1)
    private val alex = Player("p2", "Alex", 1)
    private val camille = Player("p3", "Camille", 1, guest = true)

    private val etat = AppState(
        allPlayers = listOf(leo, alex, camille),
        allDecks = listOf(
            Deck(id = "d1", name = "Atraxa", ownerId = "p1"),
            Deck(id = "d3", name = "Deck de Camille", ownerId = "p3"),
            Deck(id = "dc", name = "Deck commun", ownerId = null)
        )
    )

    @Test
    fun `les invites sont separes des joueurs du foyer`() {
        assertEquals(listOf("p1", "p2"), etat.regulars.map { it.id })
        assertEquals(listOf("p3"), etat.guests.map { it.id })
        // Tous restent des joueurs à part entière.
        assertEquals(3, etat.players.size)
    }

    @Test
    fun `un invite ne peut pas devenir joueur de reference`() {
        val sansReguliers = AppState(allPlayers = listOf(camille))
        // playerOne/playerTwo servent de valeurs par défaut : un invité ne doit pas s'y glisser.
        assertFalse(sansReguliers.playerOne.guest)
        assertFalse(sansReguliers.playerTwo.guest)
    }

    @Test
    fun `les invites sont proposes apres les joueurs du foyer`() {
        assertEquals(listOf("p1", "p2", "p3"), etat.playersOrdered.map { it.id })
    }

    @Test
    fun `un deck d invite est reconnu comme tel`() {
        assertTrue(etat.deckBelongsToGuest(etat.decks.first { it.id == "d3" }))
        assertFalse(etat.deckBelongsToGuest(etat.decks.first { it.id == "d1" }))
        // Un deck commun n'appartient à personne, donc pas à un invité.
        assertFalse(etat.deckBelongsToGuest(etat.decks.first { it.id == "dc" }))
    }

    @Test
    fun `les decks du foyer excluent ceux des invites`() {
        val duFoyer = etat.decks.filterNot { etat.deckBelongsToGuest(it) }
        assertEquals(listOf("d1", "dc"), duFoyer.map { it.id }.sorted())
    }

    @Test
    fun `le statut d invite se synchronise entre les telephones`() {
        val local = AppState(allPlayers = listOf(leo, alex, camille.copy(guest = false, updatedAt = 1)))
        val distant = AppState(allPlayers = listOf(camille.copy(guest = true, updatedAt = 50)))
        val fusion = SyncMerge.merge(local, distant)
        assertEquals(listOf("p3"), fusion.guests.map { it.id })
    }

    @Test
    fun `un changement plus ancien ne retrograde pas un joueur`() {
        val local = AppState(allPlayers = listOf(camille.copy(guest = false, updatedAt = 100)))
        val distant = AppState(allPlayers = listOf(camille.copy(guest = true, updatedAt = 10)))
        assertTrue(SyncMerge.merge(local, distant).guests.isEmpty())
    }

    @Test
    fun `un etat anterieur aux invites n en declare aucun`() {
        val ancien = AppState(allPlayers = listOf(leo, alex))
        assertTrue(ancien.guests.isEmpty())
        assertEquals(2, ancien.regulars.size)
    }
}
