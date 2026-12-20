package com.alfleyla.zeituna.data

private val hello = Phrase("مَرْحَبًا", "marḥaban", "Hello")
private val peace = Phrase("السَّلَامُ عَلَيْكُمْ", "as-salaamu ʿalaykum", "Peace be upon you (a greeting for everyone)")
private val peaceReply = Phrase("وَعَلَيْكُمُ السَّلَامُ", "wa-ʿalaykumu s-salaam", "And peace be upon you (answer)")
private val goodMorning = Phrase("صَبَاحُ الخَيْرِ", "sabaaḥu l-khayr", "Good morning")
private val goodMorningReply = Phrase("صَبَاحُ النُّورِ", "sabaaḥu n-nuur", "Good morning (answer)")
private val goodEvening = Phrase("مَسَاءُ الخَيْرِ", "masaa’u l-khayr", "Good evening")
private val goodEveningReply = Phrase("مَسَاءُ النُّورِ", "masaa’u n-nuur", "Good evening (answer)")
private val howAreYouMan = Phrase("كَيْفَ حَالُكَ؟", "kayfa ḥaaluka?", "How are you? (to a man)")
private val howAreYouWoman = Phrase("كَيْفَ حَالُكِ؟", "kayfa ḥaaluki?", "How are you? (to a woman)")
private val well = Phrase("أَنَا بِخَيْرٍ، الحَمْدُ لله", "ana bi-khayr, al-ḥamdu lillaah", "I’m well, thank God")
private val nameMan = Phrase("مَا اسْمُكَ؟", "ma smuka?", "What’s your name? (to a man)")
private val nameWoman = Phrase("مَا اسْمُكِ؟", "ma smuki?", "What’s your name? (to a woman)")
private val myName = Phrase("اِسْمِي …", "ismi …", "My name is …")
private val niceToMeetYou = Phrase("تَشَرَّفْنَا", "tasharrafna", "Nice to meet you")
private val fromMan = Phrase("مِنْ أَيْنَ أَنْتَ؟", "min ayna anta?", "Where are you from? (to a man)")
private val fromWoman = Phrase("مِنْ أَيْنَ أَنْتِ؟", "min ayna anti?", "Where are you from? (to a woman)")
private val iAmFrom = Phrase("أَنَا مِنْ …", "ana min …", "I am from …")
private val goodbye = Phrase("مَعَ السَّلَامَةِ", "maʿa s-salaama", "Goodbye")

private val lesson1 = CourseLesson(
    id = "arb-a1-1",
    number = 1,
    isFree = true,
    title = "Marḥaban! Meeting someone new",
    summary = "Say hello, give your name and say where you are from.",
    phrases = listOf(
        hello, peace, peaceReply, goodMorning, goodMorningReply, goodEvening, goodEveningReply,
        howAreYouMan, howAreYouWoman, well, nameMan, nameWoman, myName, niceToMeetYou,
        fromMan, fromWoman, iAmFrom, goodbye
    ),
    dialogueTitle = "At a language school",
    dialogue = listOf(
        DialogueLine("Zeituna", Phrase("مَسَاءُ الخَيْرِ! اِسْمِي زَيْتُونَة. مَا اسْمُكَ؟", "masaa’u l-khayr! ismi Zaytuuna. ma smuka?", "Good evening! My name is Zeituna. What’s your name?")),
        DialogueLine("Daniel", Phrase("مَسَاءُ النُّورِ! اِسْمِي دَانيَال.", "masaa’u n-nuur! ismi Daaniyaal.", "Good evening! My name is Daniel.")),
        DialogueLine("Zeituna", Phrase("تَشَرَّفْنَا يَا دَانيَال. مِنْ أَيْنَ أَنْتَ؟", "tasharrafna ya Daaniyaal. min ayna anta?", "Nice to meet you, Daniel. Where are you from?")),
        DialogueLine("Daniel", Phrase("أَنَا مِنْ إِسْبَانيَا، مِنْ غَرْنَاطَة. وَأَنْتِ؟", "ana min isbaanya, min gharnaata. wa-anti?", "I’m from Spain, from Granada. And you?")),
        DialogueLine("Zeituna", Phrase("أَنَا مِنْ مِصْر، مِنْ سِيوَة. سِيوَة مَدِينَةُ الزَّيْتُونِ!", "ana min misr, min siiwa. siiwa madiinatu z-zaytuun!", "I’m from Egypt, from Siwa. Siwa is the city of olives!"))
    ),
    pairs = listOf(hello, goodMorning, goodEvening, niceToMeetYou, iAmFrom, goodbye),
    situations = listOf(
        SituationQuestion("Someone says “as-salaamu ʿalaykum”. What do you answer?", listOf(peaceReply, goodMorningReply, goodbye)),
        SituationQuestion("Someone says “sabaaḥu l-khayr”. What do you answer?", listOf(goodMorningReply, goodEveningReply, peaceReply)),
        SituationQuestion("You want to know how your friend Karim is.", listOf(howAreYouMan, howAreYouWoman, niceToMeetYou)),
        SituationQuestion("You meet a woman and want to know her name.", listOf(nameWoman, nameMan, fromWoman)),
        SituationQuestion("You want to know which country Omar comes from.", listOf(fromMan, nameMan, fromWoman)),
        SituationQuestion("You are leaving the party.", listOf(goodbye, hello, goodEveningReply))
    ),
    wordOrder = listOf(
        WordOrderQuestion("My name is Zeituna, and I am from Egypt.", listOf("اِسْمِي", "زَيْتُونَة،", "وَأَنَا", "مِنْ", "مِصْر.")),
        WordOrderQuestion("How are you, Karim?", listOf("كَيْفَ", "حَالُكَ", "يَا", "كَرِيم؟")),
        WordOrderQuestion("Good evening. What’s your name? (to a woman)", listOf("مَسَاءُ", "الخَيْرِ.", "مَا", "اسْمُكِ؟")),
        WordOrderQuestion("I am from Spain. And you? (to a man)", listOf("أَنَا", "مِنْ", "إِسْبَانيَا.", "وَأَنْتَ؟"))
    ),
    homework = listOf(
        HomeworkTask(
            id = "arb-a1-1-hw-record",
            title = "Record yourself",
            text = "Make a voice message of 20 seconds: a greeting, your name, where you are from, goodbye. Play it to your teacher in your next lesson."
        ),
        HomeworkTask(
            id = "arb-a1-1-hw-read",
            title = "Complete and read aloud",
            text = "Write your own name and country, then read it three times.",
            arabic = "مَرْحَبًا!\nاِسْمِي ………\nأَنَا مِنْ ………"
        ),
        HomeworkTask(
            id = "arb-a1-1-hw-write",
            title = "Write by hand",
            text = "Choose three phrases from this lesson and write each one three times in Arabic. Show them to your teacher."
        )
    )
)

/** The lessons of "Fusha, A1", in order. */
val fushaA1Lessons = listOf(lesson1, fushaFamilyLesson)

/** The lessons on the website for one level. Empty when there are none yet. */
fun lessonsFor(kind: ArabicKind, level: CourseLevel): List<CourseLesson> = when {
    level != CourseLevel.A1 -> emptyList()
    kind == ArabicKind.Egyptian -> egyptianA1Lessons
    else -> fushaA1Lessons
}
