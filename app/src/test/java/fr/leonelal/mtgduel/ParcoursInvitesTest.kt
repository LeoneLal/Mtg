package fr.leonelal.mtgduel

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import fr.leonelal.mtgduel.ui.AppRoot
import fr.leonelal.mtgduel.ui.AppViewModel
import fr.leonelal.mtgduel.ui.theme.MtgDuelTheme
import kotlin.test.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Une partie avec un invité qui amène son propre deck. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParcoursInvitesTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var viewModel: AppViewModel

    @Before
    fun repartirDeZero() {
        viewModel = viewModelIsole()
    }

    private fun ouvrirApp() {
        compose.setContent { MtgDuelTheme { AppRoot(viewModel) } }
    }

    private fun ajouterInvite(nom: String) {
        compose.onNodeWithTag("onglet-settings").performClick()
        compose.onNodeWithTag("ajouter-invite").performScrollTo().performClick()
        compose.onNodeWithTag("nom-nouveau-joueur").performTextInput(nom)
        compose.onNodeWithText("Ajouter").performClick()
    }

    private fun creerDeck(nom: String, proprietaire: String) {
        compose.onNodeWithTag("onglet-decks").performClick()
        compose.onNodeWithTag("fab-nouveau-deck").performClick()
        compose.onNodeWithTag("nom-du-deck").performTextInput(nom)
        compose.onNodeWithText(proprietaire).performScrollTo().performClick()
        compose.onNodeWithText("Créer le deck").performScrollTo().performClick()
    }

    @Test
    fun `un invite apparait dans sa propre section des reglages`() {
        ouvrirApp()
        ajouterInvite("Camille")

        // Elle n'est pas comptée parmi les joueurs du foyer.
        compose.onAllNodes(hasTestTag("nom-joueur-reglages-3")).assertCountEquals(0)
        compose.onNodeWithTag("nom-invite-reglages-1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Invités de passage").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `le deck d un invite est range a part`() {
        ouvrirApp()
        ajouterInvite("Camille")
        creerDeck("Atraxa", "Moi")
        creerDeck("Deck de Camille", "Camille")

        compose.onNodeWithTag("onglet-decks").performClick()
        compose.onNodeWithText("Camille (invité)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Deck de Camille").assertIsDisplayed()
    }

    @Test
    fun `une partie avec un invite ne compte pas dans le tableau de score`() {
        ouvrirApp()
        ajouterInvite("Camille")
        creerDeck("Atraxa", "Moi")
        creerDeck("Krenko", "Mon copain")
        creerDeck("Deck de Camille", "Camille")

        compose.onNodeWithTag("onglet-games").performClick()
        compose.onNodeWithTag("fab-nouvelle-partie").performClick()
        compose.onNodeWithTag("plus-joueur-mtg").performScrollTo().performClick()

        listOf("Atraxa", "Krenko", "Deck de Camille").forEachIndexed { index, deck ->
            compose.onNodeWithTag("deck-$index").performScrollTo().performClick()
            compose.onNodeWithTag("option-$deck").performClick()
        }
        // C'est l'invitée qui gagne (son identifiant est tiré au hasard à la création).
        val camille = viewModel.state.value.guests.single().id
        compose.onNodeWithTag("vainqueur-$camille").performScrollTo().performClick()
        compose.onNodeWithText("Enregistrer la partie").performScrollTo().performClick()

        // La partie est bien là…
        compose.onNodeWithText("1 partie jouée").assertIsDisplayed()
        // …signalée comme hors score…
        compose.onNodeWithText("dont 1 partie avec des invités, hors score").assertIsDisplayed()
        // …alors que la victoire de l'invitée n'a crédité personne : le foyer reste à 0 – 0.
        assertEquals(0, viewModel.state.value.regulars.count { joueur ->
            viewModel.state.value.games.any { it.winnerId == joueur.id }
        })

        // L'invitée apparaît bien dans la carte de la partie.
        compose.onNodeWithTag("liste-parties").performScrollToNode(hasText("Camille"))
        compose.onNodeWithText("Camille").assertIsDisplayed()
    }

    @Test
    fun `les statistiques ne listent pas les invites`() {
        ouvrirApp()
        ajouterInvite("Camille")
        creerDeck("Atraxa", "Moi")
        creerDeck("Krenko", "Mon copain")
        creerDeck("Deck de Camille", "Camille")

        compose.onNodeWithTag("onglet-games").performClick()
        compose.onNodeWithTag("fab-nouvelle-partie").performClick()
        compose.onNodeWithTag("plus-joueur-mtg").performScrollTo().performClick()
        listOf("Atraxa", "Krenko", "Deck de Camille").forEachIndexed { index, deck ->
            compose.onNodeWithTag("deck-$index").performScrollTo().performClick()
            compose.onNodeWithTag("option-$deck").performClick()
        }
        compose.onNodeWithTag("vainqueur-p1").performScrollTo().performClick()
        compose.onNodeWithText("Enregistrer la partie").performScrollTo().performClick()

        compose.onNodeWithTag("onglet-stats").performClick()
        compose.onNodeWithTag("liste-stats").performScrollToNode(hasText("Dont avec des invités"))
        compose.onNodeWithText("Dont avec des invités").assertIsDisplayed()
        // Le deck de l'invitée n'entre pas dans le bilan par deck.
        compose.onNodeWithTag("liste-stats")
            .performScrollToNode(hasText("Vos decks uniquement : ceux des invités ne sont pas comptés ici."))
        compose.onNodeWithText("Vos decks uniquement : ceux des invités ne sont pas comptés ici.")
            .assertIsDisplayed()
    }
}
