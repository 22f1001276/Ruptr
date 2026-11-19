package com.ruptr.app.data

import java.time.LocalDate

data class Quote(val text: String, val author: String?)

/**
 * One quote for each evening's reflection. The day picks it, so the notification and the
 * reflection screen agree and it stays the same until midnight.
 *
 * Attributed lines are long-standing public-domain sayings and translations; lines without an
 * author are RUPTR's own.
 */
object DailyQuotes {
    fun forDay(date: LocalDate): Quote = QUOTES[Math.floorMod(date.toEpochDay(), QUOTES.size.toLong()).toInt()]

    fun today(): Quote = forDay(LocalDate.now())

    internal val QUOTES = listOf(
        Quote("No man is free who is not master of himself.", "Epictetus"),
        Quote("We suffer more often in imagination than in reality.", "Seneca"),
        Quote("An urge is a wave. You do not have to ride it to the shore.", null),
        Quote("Mastering others is strength. Mastering yourself is true power.", "Lao Tzu"),
        Quote("Arise, awake, and stop not till the goal is reached.", "Swami Vivekananda"),
        Quote("Fall seven times, stand up eight.", "Japanese proverb"),
        Quote("Difficulties strengthen the mind, as labour does the body.", "Seneca"),
        Quote("One honest night at a time is how a new life is built.", null),
        Quote("Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius"),
        Quote("Strength does not come from physical capacity. It comes from an indomitable will.", "Mahatma Gandhi"),
        Quote("First say to yourself what you would be; and then do what you have to do.", "Epictetus"),
        Quote("The journey of a thousand miles begins with a single step.", "Lao Tzu"),
        Quote("You noticed the pull today. Noticing is where freedom starts.", null),
        Quote("The soul becomes dyed with the colour of its thoughts.", "Marcus Aurelius"),
        Quote("Do not spoil what you have by desiring what you have not.", "Epicurus"),
        Quote("Begin at once to live.", "Seneca"),
        Quote("Out of suffering have emerged the strongest souls.", "Kahlil Gibran"),
        Quote("The best time to plant a tree was twenty years ago. The second best time is now.", "Chinese proverb"),
        Quote("Today counted, whatever it looked like. Tomorrow you start from here, not from zero.", null),
        Quote("Rule your mind, or it will rule you.", "Horace"),
        Quote("Little by little, one travels far.", "Spanish proverb"),
        Quote("A man is but the product of his thoughts. What he thinks, he becomes.", "Mahatma Gandhi"),
        Quote("Set your heart upon your work, but never on its reward.", "Bhagavad Gita"),
        Quote("The urge always says ‘just this once’. Your streak remembers every once.", null),
        Quote("You have power over your mind, not outside events. Realise this, and you will find strength.", "Marcus Aurelius"),
        Quote("He who is not contented with what he has would not be contented with what he would like to have.", "Socrates"),
        Quote("Discipline is choosing what you want most over what you want now.", null),
        Quote("If you want to improve, be content to be thought foolish and stupid.", "Epictetus"),
        Quote("Rest tonight. The person you are becoming is built while you sleep.", null),
        Quote("It is not that we have a short time to live, but that we waste a lot of it.", "Seneca"),
    )
}
