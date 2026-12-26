package com.example.model

import com.example.resources.Res
import com.example.resources.img_rival_captain_1797222828736
import com.example.resources.img_rival_duchess_1797222828540
import com.example.resources.img_rival_professor_1797222827787
import com.example.resources.img_thumb_aces_up
import com.example.resources.img_thumb_freecell
import com.example.resources.img_thumb_klondike
import com.example.resources.img_thumb_pyramid
import com.example.resources.img_thumb_tripeaks
import com.example.resources.img_thumb_yukon
import org.jetbrains.compose.resources.DrawableResource

enum class CardGameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val tagline: String,
    val category: String,
    val estimatedMinutes: String,
    val deckDescriptor: String,
    val thumbnailRes: DrawableResource
) {
    KLONDIKE(
        id = "klondike",
        title = "Klondike",
        subtitle = "7-Column Classic Patience",
        tagline = "Stack alternating colors, uncover hidden cards & build A–K",
        category = "Grand Patience",
        estimatedMinutes = "4–7 min",
        deckDescriptor = "7 Columns · Draw 1/3",
        thumbnailRes = Res.drawable.img_thumb_klondike
    ),
    FREECELL(
        id = "freecell",
        title = "FreeCell",
        subtitle = "Open-Deck Strategy",
        tagline = "All 52 cards face-up—use 4 brass cells to untangle cascades",
        category = "Pure Tactics",
        estimatedMinutes = "5–9 min",
        deckDescriptor = "4 Cells · Open Deck",
        thumbnailRes = Res.drawable.img_thumb_freecell
    ),
    PYRAMID(
        id = "pyramid",
        title = "Pyramid",
        subtitle = "Pairs Summing to 13",
        tagline = "Clear Kings solo and match exposed pairs adding up to 13",
        category = "Pairing Puzzle",
        estimatedMinutes = "3–5 min",
        deckDescriptor = "28-Card Pyramid",
        thumbnailRes = Res.drawable.img_thumb_pyramid
    ),
    TRIPEAKS(
        id = "tripeaks",
        title = "TriPeaks",
        subtitle = "High-Streak Cascade",
        tagline = "Chain cards one rank up or down to clear all three peaks",
        category = "Streak Solitaire",
        estimatedMinutes = "2–4 min",
        deckDescriptor = "3 Peaks · Streaks",
        thumbnailRes = Res.drawable.img_thumb_tripeaks
    ),
    YUKON(
        id = "yukon",
        title = "Yukon",
        subtitle = "No-Stock Group Moves",
        tagline = "Lift any face-up card with its whole stack—no stock needed",
        category = "Bold Patience",
        estimatedMinutes = "5–8 min",
        deckDescriptor = "52 Cards · Free Lifts",
        thumbnailRes = Res.drawable.img_thumb_yukon
    ),
    ACES_UP(
        id = "aces_up",
        title = "Aces Up",
        subtitle = "4-Pile Discard Patience",
        tagline = "Discard lower matching suits until only the four Aces stand",
        category = "Fast Classic",
        estimatedMinutes = "2–4 min",
        deckDescriptor = "4 Piles · Aces High",
        thumbnailRes = Res.drawable.img_thumb_aces_up
    )
}

enum class KlondikeDrawMode(val count: Int, val label: String) {
    DRAW_ONE(1, "Draw 1"),
    DRAW_THREE(3, "Draw 3")
}

enum class CompanionId(
    val id: String,
    val displayName: String,
    val title: String,
    val coachingStyle: String,
    val signatureGame: CardGameType,
    val bio: String,
    val portraitRes: DrawableResource,
    val greetings: List<String>,
    val cheerQuips: List<String>,
    val hintPrefix: String,
    val stuckQuips: List<String>,
    val victoryQuips: List<String>,
    val undoQuips: List<String>
) {
    CAPTAIN(
        id = "captain",
        displayName = "Capt. Redbeard",
        title = "Jovial Sea Dog",
        coachingStyle = "Hearty Encouragement",
        signatureGame = CardGameType.TRIPEAKS,
        bio = "A warm-hearted retired navigator who knows every patience game from long lantern-lit watches at sea. Always ready with a cheer and a steady bearing.",
        portraitRes = Res.drawable.img_rival_captain_1797222828736,
        greetings = listOf(
            "Ahoy! Freshly shuffled cards and fair winds—I'm right beside you if you want a hint!",
            "Pull up a chair by the brass lamp, matey—let's clear this table together!",
            "Steady as she goes! Tap my portrait or Hint anytime you want a lookout."
        ),
        cheerQuips = listOf(
            "Blimey, what a smooth play! Full wind in your sails!",
            "Ha! You spotted that sequence like a lighthouse in the fog!",
            "Splendid work, matey—the table's opening right up!",
            "That's the spirit! Keep that streak rolling across the baize!"
        ),
        hintPrefix = "Ahoy, try this:",
        stuckQuips = listOf(
            "Choppy waters ahead—no clear moves left. Try Undo to chart a new course, or deal a fresh deck!",
            "Looks like we hit a calm patch, friend. Step back with Undo or cut a new deck!"
        ),
        victoryQuips = listOf(
            "Huzzah! You cleared the entire table in grand style! Tea's on the captain!",
            "Shipshape and triumphant! That was masterfully navigated from first card to last!"
        ),
        undoQuips = listOf(
            "Smart seamanship—always wise to tack back and test a better line!",
            "Rewinding the compass one turn. Let's see where this course leads!"
        )
    ),
    DUCHESS(
        id = "duchess",
        displayName = "Lady Evelyn",
        title = "Parlour Tactician",
        coachingStyle = "Poised Strategy",
        signatureGame = CardGameType.KLONDIKE,
        bio = "Hostess of the Grand Drawing Room and lifelong devotee of patience games. Offers poised, practical tips to keep every sequence effortless.",
        portraitRes = Res.drawable.img_rival_duchess_1797222828540,
        greetings = listOf(
            "Delightful—the tea is poured and the deck is cut. Do call on me if you'd like a second pair of eyes.",
            "A peaceful solitaire hand is the finest evening company. I'll be cheering from the parlour chair.",
            "Everything is laid neatly on the baize. Tap Hint whenever you wish for a parlour suggestion."
        ),
        cheerQuips = listOf(
            "Oh, how elegant! Everything falls so neatly into place.",
            "Bravo—a wonderfully tidy maneuver!",
            "Marvelous poise! Uncovering those hidden cards changes the whole hand.",
            "Lovely sequence, darling—keep that graceful rhythm!"
        ),
        hintPrefix = "A poised suggestion:",
        stuckQuips = listOf(
            "No further plays appear on the felt. A quick Undo or a fresh deal will set things right.",
            "A stubborn shuffle indeed—shall we step back a move or deal anew?"
        ),
        victoryQuips = listOf(
            "Magnificent! Not a single card out of place—a triumph worthy of the Grand Drawing Room!",
            "Splendidly solved! That finish was pure elegance."
        ),
        undoQuips = listOf(
            "A thoughtful revision—the best tacticians always explore another branch.",
            "Card returned neatly to its spot. Let's try a finer sequence."
        )
    ),
    PROFESSOR(
        id = "professor",
        displayName = "Prof. Barnaby",
        title = "Grandmaster Scholar",
        coachingStyle = "Analytical Insights",
        signatureGame = CardGameType.FREECELL,
        bio = "Author of seven volumes on Parlour Patience and card combinatorics. Loves spotting hidden chains, optimal pairs, and deep FreeCell rescues.",
        portraitRes = Res.drawable.img_rival_professor_1797222827787,
        greetings = listOf(
            "Splendid! Adjusting my spectacles—let us unravel this shuffle together.",
            "Every solitaire layout is a charming puzzle in combinatorics. Tap Hint anytime for an analysis!",
            "A crisp deal! Take your time; I'm right here to help spot hidden lines."
        ),
        cheerQuips = listOf(
            "Fascinating! Straight out of the 1894 Parlour Patience Compendium!",
            "Aha! Textbook card economy—that greatly improves your board mobility!",
            "Extraordinary foresight! You freed a pivotal rank right on cue!",
            "Capital move! The probability of clearing the deck just surged upward!"
        ),
        hintPrefix = "My analysis:",
        stuckQuips = listOf(
            "Hmm, no legal continuations remain from this state. Undo a few moves to branch differently, or cut a fresh deal!",
            "A mathematical cul-de-sac—nothing an Undo or a freshly shuffled deck cannot solve!"
        ),
        victoryQuips = listOf(
            "Extraordinary! I must record that flawless solution in my parlour notebook!",
            "Q.E.D.! A masterclass in patience and foresight—bravo!"
        ),
        undoQuips = listOf(
            "Backtracking is the heart of combinatorial mastery—well reconsidered!",
            "One step back to preserve optimal options. Proceed when ready!"
        )
    );

    fun formatHint(detail: String): String = "$hintPrefix $detail"

    companion object {
        fun fromId(id: String): CompanionId = entries.find { it.id == id } ?: DUCHESS
    }
}

enum class GameOutcome {
    ONGOING,
    WON,
    STUCK
}

data class SessionTally(
    val wins: Int = 0,
    val deals: Int = 0,
    val bestScore: Int = 0
)

data class RuleSection(
    val heading: String,
    val body: String
)

data class GameRulebook(
    val game: CardGameType,
    val objective: String,
    val sections: List<RuleSection>,
    val parlorTip: String
)

object ParlorRulebooks {
    fun forGame(game: CardGameType): GameRulebook = when (game) {
        CardGameType.KLONDIKE -> GameRulebook(
            game = game,
            objective = "Build all four suit Foundations up from Ace to King to clear every card from the table.",
            sections = listOf(
                RuleSection("Tableau Stacking", "Build the 7 columns downward in alternating colors (e.g., red 7 on black 8). Only a King—or a sequence starting with a King—may fill an empty column."),
                RuleSection("Stock & Waste", "Tap the Stock pile to turn 1 card (or 3 cards in Draw 3 mode) onto the Waste pile. When the Stock empties, tap it again to recycle the Waste."),
                RuleSection("Tap to Move & Auto-Finish", "Tap a card to select it, then tap a destination column or Foundation—or tap a selected card a second time to send it straight to a matching Foundation! Aces go home on their own as soon as they're free. Once all hidden cards are uncovered, tap Auto-Finish to sweep the deck home.")
            ),
            parlorTip = "Prioritize uncovering face-down cards in the tallest columns before moving cards from the Waste pile."
        )
        CardGameType.FREECELL -> GameRulebook(
            game = game,
            objective = "Move all 52 open cards into the four suit Foundations from Ace to King using the 4 Free Cells as temporary parking.",
            sections = listOf(
                RuleSection("Free Cells & Columns", "Each of the 4 brass Free Cells holds a single card. Tableau columns build downward in alternating colors, and any card or legal sequence can move into an empty column."),
                RuleSection("Smart Supermoves", "Tap any card inside an alternating-color sequence to move the entire run at once—automatically enabled whenever you have enough empty Free Cells and empty columns to support the transfer!"),
                RuleSection("Foundations", "Aces go home to the Foundations on their own as soon as they're free. Tap a top card twice or tap its matching Foundation slot to send the next card of its suit home.")
            ),
            parlorTip = "Keep at least two Free Cells open whenever possible; an empty tableau column doubles how many cards you can shift at once!"
        )
        CardGameType.PYRAMID -> GameRulebook(
            game = game,
            objective = "Clear all 28 cards from the seven-row Pyramid by removing Kings and pairs of cards that sum to 13.",
            sections = listOf(
                RuleSection("Exposed Cards", "Only cards not covered by any card in the row below are active and glowing. Removing cards uncovers the row above."),
                RuleSection("Making 13", "Values are A=1, 2–10=face value, J=11, Q=12, K=13. Tap any exposed King to clear it immediately! Tap two exposed cards summing to 13 (Q+A, J+2, 10+3, 9+4, 8+5, 7+6) to remove both."),
                RuleSection("Stock & Waste Pairing", "You may pair exposed Pyramid cards with each other, or pair an exposed Pyramid card with the top of the Waste pile. Tap the Stock to turn fresh cards; you get 2 full recycles of the deck.")
            ),
            parlorTip = "Always clear Pyramid-to-Pyramid pairs before using Waste cards, and favor pairs that uncover two cards at once!"
        )
        CardGameType.TRIPEAKS -> GameRulebook(
            game = game,
            objective = "Clear all three emerald peaks (28 cards) before running out of cards in the Stock pile.",
            sections = listOf(
                RuleSection("One Up or One Down", "Tap any face-up exposed card that is exactly 1 rank higher or 1 rank lower than the active center card—suit doesn't matter, and Kings wrap smoothly to Aces (K ↔ A)!"),
                RuleSection("Uncovering Peaks", "Clearing both supporting cards beneath a face-down card flips it face-up immediately. Clearing the tip of a peak awards a +150 Peak Bonus!"),
                RuleSection("Building Streaks", "Every consecutive card swept without tapping Stock raises your streak and its payout (+15, +30, +45…). Tap Stock only when no streak remains.")
            ),
            parlorTip = "When two exposed cards can be played, look one step ahead—pick the branch that chains into another adjacent card or flips a hidden peak card!"
        )
        CardGameType.YUKON -> GameRulebook(
            game = game,
            objective = "Build all four suit Foundations up from Ace to King using all 52 cards dealt directly onto the 7 columns.",
            sections = listOf(
                RuleSection("Free Group Lifting", "Unlike Klondike, there is no Stock pile—and you may pick up ANY face-up card together with every card stacked on top of it, even if the cards above it are not in sequence!"),
                RuleSection("Placement Rules", "The bottom card of the lifted group must land on an opposite-color card one rank higher (e.g., move a 6♠ and everything atop it onto a 7♥). Empty columns accept any King (plus whatever sits atop it)."),
                RuleSection("Foundations", "Single exposed top cards build upward by suit from Ace to King in the four top brass slots.")
            ),
            parlorTip = "Focus early on exposing face-down cards in columns 4–7 and rescuing buried Aces and Twos—empty columns are huge levers for Kings!"
        )
        CardGameType.ACES_UP -> GameRulebook(
            game = game,
            objective = "Discard every non-Ace card until the Stock is empty and only the four Aces remain—one in each column!",
            sections = listOf(
                RuleSection("Discarding Matching Suits", "Compare the top cards of all 4 columns. Whenever two or more share the same suit, tap any lower-ranked card of that suit to discard it! Aces are the highest rank (higher than Kings)."),
                RuleSection("Using Empty Columns", "When a column empties, you can move any top card into it to dig down to buried cards. With one open column, a single tap on a card sitting atop others moves it there. Otherwise tap the card, then the open column—or tap the open column first, then any card (even one you could discard)."),
                RuleSection("Dealing Four", "Whenever no more discards or helpful shifts remain, tap the Stock pile to deal 1 fresh card onto each of the 4 columns.")
            ),
            parlorTip = "Move an Ace into an empty column only if it sits right atop a deep stack you want to uncover—otherwise park a high non-Ace card there to hunt for discards!"
        )
    }
}
