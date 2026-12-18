package com.example.engine

import kotlin.random.Random

enum class Suit(
    val symbol: String,
    val displayName: String,
    val isRed: Boolean,
    val sortOrder: Int
) {
    CLUBS("♣", "Clubs", false, 0),
    DIAMONDS("♦", "Diamonds", true, 1),
    SPADES("♠", "Spades", false, 2),
    HEARTS("♥", "Hearts", true, 3)
}

enum class Rank(
    val label: String,
    val pipValue: Int,
    val aceHighValue: Int
) {
    ACE("A", 1, 14),
    TWO("2", 2, 2),
    THREE("3", 3, 3),
    FOUR("4", 4, 4),
    FIVE("5", 5, 5),
    SIX("6", 6, 6),
    SEVEN("7", 7, 7),
    EIGHT("8", 8, 8),
    NINE("9", 9, 9),
    TEN("10", 10, 10),
    JACK("J", 11, 11),
    QUEEN("Q", 12, 12),
    KING("K", 13, 13)
}

data class PlayingCard(
    val suit: Suit,
    val rank: Rank
) {
    val id: String get() = "${rank.label}_${suit.name}"
    val shortLabel: String get() = "${rank.label}${suit.symbol}"
    val isRed: Boolean get() = suit.isRed

    fun isOppositeColor(other: PlayingCard): Boolean = this.isRed != other.isRed

    fun canStackBelowDescendingAlternating(target: PlayingCard): Boolean =
        this.isOppositeColor(target) && this.rank.pipValue == target.rank.pipValue - 1

    fun canBuildOnFoundation(foundationTop: PlayingCard?): Boolean =
        if (foundationTop == null) {
            this.rank == Rank.ACE
        } else {
            this.suit == foundationTop.suit && this.rank.pipValue == foundationTop.rank.pipValue + 1
        }

    fun isAdjacentRankWrapping(other: PlayingCard): Boolean {
        val diff = kotlin.math.abs(this.rank.pipValue - other.rank.pipValue)
        return diff == 1 || diff == 12 // King (13) <-> Ace (1)
    }

    override fun toString(): String = shortLabel
}

data class TableauCard(
    val card: PlayingCard,
    val faceUp: Boolean = true
)

object DeckFactory {
    fun standardDeck(random: Random = Random.Default): List<PlayingCard> {
        val cards = ArrayList<PlayingCard>(52)
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                cards.add(PlayingCard(suit, rank))
            }
        }
        cards.shuffle(random)
        return cards
    }
}
