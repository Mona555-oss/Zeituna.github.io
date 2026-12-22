package com.alfleyla.zeituna.data

import kotlinx.serialization.Serializable

/** Something to say: in Arabic, how it sounds, and what it means. */
@Serializable
data class Phrase(val arabic: String, val sound: String, val english: String)

@Serializable
data class DialogueLine(val speaker: String, val phrase: Phrase)

/** "What do you say?" The first option is the right one; the game shuffles them. */
@Serializable
data class SituationQuestion(val situation: String, val options: List<Phrase>)

/** The words of a sentence in the right order; the game shuffles them. */
@Serializable
data class WordOrderQuestion(val english: String, val words: List<String>)

@Serializable
data class HomeworkTask(
    val id: String,
    val title: String,
    val text: String,
    val arabic: String? = null,
    val recording: Recording? = null
)

/** A recording on its publisher's own page. We link to it and never copy it. */
@Serializable
data class Recording(val label: String, val url: String, val credit: String, val bookUrl: String)

data class CourseLesson(
    val id: String,
    val number: Int,
    val title: String,
    val summary: String,
    val phrases: List<Phrase>,
    val dialogueTitle: String,
    val dialogue: List<DialogueLine>,
    val pairs: List<Phrase>,
    val situations: List<SituationQuestion>,
    val wordOrder: List<WordOrderQuestion>,
    val homework: List<HomeworkTask>,
    /** A short explanation shown at the top of the lesson, before the games. */
    val note: String? = null,
    /** True when it comes with a lesson package the student does not have. We then only know its title. */
    val isLocked: Boolean = false
) {
    val matchId get() = "$id-match"
    val situationsId get() = "$id-say"
    val wordOrderId get() = "$id-order"

    /** Everything a student can tick off in this lesson. */
    val practiceIds get() = listOf(matchId, situationsId, wordOrderId) + homework.map { it.id }
}

private val ahlan = Phrase("أهلاً", "ahlan", "Hello")
private val goodMorning = Phrase("صباح الخير", "sabaaḥ il-kheer", "Good morning")
private val goodMorningReply = Phrase("صباح النور", "sabaaḥ in-nuur", "Good morning (answer)")
private val goodEvening = Phrase("مساء الخير", "misaa’ il-kheer", "Good evening")
private val goodEveningReply = Phrase("مساء النور", "misaa’ in-nuur", "Good evening (answer)")
private val howAreYouMan = Phrase("إزيَّك؟", "izzayyak?", "How are you? (to a man)")
private val howAreYouWoman = Phrase("إزيِّك؟", "izzayyik?", "How are you? (to a woman)")
private val wellMan = Phrase("كويس، الحمد لله", "kwayyis, il-ḥamdu lillaah", "Fine, thank God (a man says)")
private val wellWoman = Phrase("كويسة، الحمد لله", "kwayyisa, il-ḥamdu lillaah", "Fine, thank God (a woman says)")
private val nameMan = Phrase("إنتَ اسمك إيه؟", "inta ismak eeh?", "What’s your name? (to a man)")
private val nameWoman = Phrase("إنتي اسمك إيه؟", "inti ismik eeh?", "What’s your name? (to a woman)")
private val myName = Phrase("أنا اسمي …", "ana ismi …", "My name is …")
private val niceToMeetYou = Phrase("اتشرفنا", "itsharrafna", "Nice to meet you")
private val fromMan = Phrase("إنتَ منين؟", "inta mineen?", "Where are you from? (to a man)")
private val fromWoman = Phrase("إنتي منين؟", "inti mineen?", "Where are you from? (to a woman)")
private val iAmFrom = Phrase("أنا من …", "ana min …", "I am from …")
private val goodbye = Phrase("مع السلامة", "maʿa s-salaama", "Goodbye")

/** The listening for the first Egyptian lessons, on the publisher’s page. */
private val kallimniModule1 = Recording(
    label = "Open the recordings",
    url = "https://soundcloud.com/aucpress/sets/kallimni-arabi-1-module-01",
    credit = "Kallimni ʿArabi Bishweesh by Samia Louis, AUC Press, Module 1, on the publisher’s own page.",
    bookUrl = "https://aucpress.com/9789774162206/kallimni-arabi-bishweesh/"
)

private val lesson1 = CourseLesson(
    id = "arz-a1-1",
    number = 1,
    title = "Ahlan! Meeting someone new",
    summary = "Say hello, give your name and say where you are from.",
    phrases = listOf(
        ahlan, goodMorning, goodMorningReply, goodEvening, goodEveningReply,
        howAreYouMan, howAreYouWoman, wellMan, wellWoman,
        nameMan, nameWoman, myName, niceToMeetYou,
        fromMan, fromWoman, iAmFrom, goodbye
    ),
    dialogueTitle = "At a café in Cairo",
    dialogue = listOf(
        DialogueLine("Zeituna", Phrase("مساء الخير! أنا اسمي زيتونة. وإنتي اسمك إيه؟", "misaa’ il-kheer! ana ismi Zeituna. w-inti ismik eeh?", "Good evening! My name is Zeituna. And what’s your name?")),
        DialogueLine("Lucía", Phrase("مساء النور! أنا اسمي لوسيا.", "misaa’ in-nuur! ana ismi Lucía.", "Good evening! My name is Lucía.")),
        DialogueLine("Zeituna", Phrase("اتشرفنا يا لوسيا. إنتي منين؟", "itsharrafna ya Lucía. inti mineen?", "Nice to meet you, Lucía. Where are you from?")),
        DialogueLine("Lucía", Phrase("أنا من إسبانيا، من غرناطة. وإنتي؟", "ana min isbanya, min gharnaata. w-inti?", "I’m from Spain, from Granada. And you?")),
        DialogueLine("Zeituna", Phrase("أنا من مصر، من سيوة. مدينة الزيتون!", "ana min masr, min siiwa. madiinit iz-zatuun!", "I’m from Egypt, from Siwa. The city of olives!"))
    ),
    pairs = listOf(ahlan, goodMorning, goodEvening, niceToMeetYou, iAmFrom, goodbye),
    situations = listOf(
        SituationQuestion("Someone says “sabaaḥ il-kheer”. What do you answer?", listOf(goodMorningReply, goodEveningReply, goodbye)),
        SituationQuestion("You want to know how your friend Karim is.", listOf(howAreYouMan, howAreYouWoman, niceToMeetYou)),
        SituationQuestion("You meet a woman and want to know her name.", listOf(nameWoman, nameMan, fromWoman)),
        SituationQuestion("You ask Mona how she is. She is well. What does she say?", listOf(wellWoman, wellMan, goodMorningReply)),
        SituationQuestion("You want to know which country Omar comes from.", listOf(fromMan, nameMan, fromWoman)),
        SituationQuestion("You are leaving the party.", listOf(goodbye, ahlan, goodEveningReply))
    ),
    wordOrder = listOf(
        WordOrderQuestion("My name is Zeituna.", listOf("أنا", "اسمي", "زيتونة")),
        WordOrderQuestion("How are you, Karim?", listOf("إزيَّك", "يا", "كريم؟")),
        WordOrderQuestion("What’s your name? (to a woman)", listOf("إنتي", "اسمك", "إيه؟")),
        WordOrderQuestion("I am from Spain. And you?", listOf("أنا", "من", "إسبانيا.", "وإنتي؟"))
    ),
    homework = listOf(
        HomeworkTask(
            id = "arz-a1-1-hw-record",
            title = "Record yourself",
            text = "Make a voice message of 20 seconds: a greeting, your name, where you are from, goodbye. Play it to your teacher in your next lesson."
        ),
        HomeworkTask(
            id = "arz-a1-1-hw-read",
            title = "Complete and read aloud",
            text = "Write your own name and country, then read it three times.",
            arabic = "أهلاً!\nأنا اسمي ………\nأنا من ………"
        ),
        HomeworkTask(
            id = "arz-a1-1-hw-listen",
            title = "Listen again",
            text = "Play the track your teacher chose once a day. Notice one more word each time.",
            recording = kallimniModule1
        )
    )
)

/** The free lesson of "Egyptian Arabic, A1". The others are in Supabase, see [LessonRepository]. */
internal val freeEgyptianLesson = lesson1
