package com.alfleyla.zeituna.data

private val whoMan = Phrase("مَنْ هَذَا؟", "man haadha?", "Who is this? (a man)")
private val whoWoman = Phrase("مَنْ هَذِهِ؟", "man haadhihi?", "Who is this? (a woman)")
private val thisIsFather = Phrase("هَذَا أَبِي", "haadha abi", "This is my father")
private val thisIsMother = Phrase("هَذِهِ أُمِّي", "haadhihi ummi", "This is my mother")
private val brother = Phrase("أَخِي", "akhi", "my brother")
private val sister = Phrase("أُخْتِي", "ukhti", "my sister")
private val husband = Phrase("زَوْجِي", "zawji", "my husband")
private val wife = Phrase("زَوْجَتِي", "zawjati", "my wife")
private val son = Phrase("اِبْنِي", "ibni", "my son")
private val daughter = Phrase("اِبْنَتِي", "ibnati", "my daughter")
private val siblingsMan = Phrase("هَلْ عِنْدَكَ إِخْوَةٌ؟", "hal ʿindaka ikhwa?", "Do you have brothers or sisters? (to a man)")
private val siblingsWoman = Phrase("هَلْ عِنْدَكِ إِخْوَةٌ؟", "hal ʿindaki ikhwa?", "Do you have brothers or sisters? (to a woman)")
private val haveSiblings = Phrase("عِنْدِي أَخٌ وَأُخْتٌ", "ʿindi akh wa-ukht", "I have a brother and a sister")
private val noSiblings = Phrase("لَيْسَ عِنْدِي إِخْوَةٌ", "laysa ʿindi ikhwa", "I have no brothers or sisters")
private val bigFamily = Phrase("عَائِلَتِي كَبِيرَةٌ", "ʿaa’ilati kabiira", "My family is big")
private val smallFamily = Phrase("عَائِلَتِي صَغِيرَةٌ", "ʿaa’ilati saghiira", "My family is small")

internal val fushaFamilyLesson = CourseLesson(
    id = "arb-a1-2",
    number = 2,
    title = "ʿAa’ilati: My family",
    summary = "Show who is in your family and ask about someone else’s.",
    phrases = listOf(
        whoMan, whoWoman, thisIsFather, thisIsMother, brother, sister, husband, wife, son, daughter,
        siblingsMan, siblingsWoman, haveSiblings, noSiblings, bigFamily, smallFamily
    ),
    dialogueTitle = "Looking at a photo",
    dialogue = listOf(
        DialogueLine("Daniel", Phrase("مَنْ هَذِهِ يَا زَيْتُونَة؟", "man haadhihi ya Zaytuuna?", "Who is this, Zeituna?")),
        DialogueLine("Zeituna", Phrase("هَذِهِ أُمِّي، وَهَذَا أَبِي.", "haadhihi ummi, wa-haadha abi.", "This is my mother, and this is my father.")),
        DialogueLine("Daniel", Phrase("هَلْ عِنْدَكِ إِخْوَةٌ؟", "hal ʿindaki ikhwa?", "Do you have brothers or sisters?")),
        DialogueLine("Zeituna", Phrase("نَعَمْ، عِنْدِي أَخٌ وَأُخْتٌ. وَأَنْتَ؟", "naʿam, ʿindi akh wa-ukht. wa-anta?", "Yes, I have a brother and a sister. And you?")),
        DialogueLine("Daniel", Phrase("لَا، لَيْسَ عِنْدِي إِخْوَةٌ. عَائِلَتِي صَغِيرَةٌ.", "laa, laysa ʿindi ikhwa. ʿaa’ilati saghiira.", "No, I have no brothers or sisters. My family is small.")),
        DialogueLine("Zeituna", Phrase("عَائِلَتِي كَبِيرَةٌ، مِثْلُ شَجَرَةِ الزَّيْتُونِ!", "ʿaa’ilati kabiira, mithlu shajarati z-zaytuun!", "My family is big, like the olive tree!"))
    ),
    pairs = listOf(brother, sister, son, daughter, thisIsMother, bigFamily),
    situations = listOf(
        SituationQuestion("You see a man in a photo. Ask who he is.", listOf(whoMan, whoWoman, thisIsFather)),
        SituationQuestion("You see a woman in a photo. Ask who she is.", listOf(whoWoman, whoMan, thisIsMother)),
        SituationQuestion("You show a photo of your mother.", listOf(thisIsMother, thisIsFather, whoWoman)),
        SituationQuestion("You want to know if Karim has brothers or sisters.", listOf(siblingsMan, siblingsWoman, haveSiblings)),
        SituationQuestion("You want to know if Mona has brothers or sisters.", listOf(siblingsWoman, siblingsMan, noSiblings)),
        SituationQuestion("You are an only child. Someone asks about your brothers and sisters.", listOf(noSiblings, haveSiblings, bigFamily))
    ),
    wordOrder = listOf(
        WordOrderQuestion("This is my sister, and this is my brother.", listOf("هَذِهِ", "أُخْتِي،", "وَهَذَا", "أَخِي.")),
        WordOrderQuestion("Do you have brothers or sisters, Karim?", listOf("هَلْ", "عِنْدَكَ", "إِخْوَةٌ", "يَا", "كَرِيم؟")),
        WordOrderQuestion("I have a brother and a sister.", listOf("عِنْدِي", "أَخٌ", "وَأُخْتٌ.")),
        WordOrderQuestion("My family is big. And you? (to a woman)", listOf("عَائِلَتِي", "كَبِيرَةٌ.", "وَأَنْتِ؟"))
    ),
    homework = listOf(
        HomeworkTask(
            id = "arb-a1-2-hw-record",
            title = "Record yourself",
            text = "Make a voice message of 20 seconds about your family: who they are, and if your family is big or small. Play it to your teacher in your next lesson."
        ),
        HomeworkTask(
            id = "arb-a1-2-hw-read",
            title = "Complete and read aloud",
            text = "Write about your own family, then read it three times. The lines say: This is (a man) …, This is (a woman) …, I have …, My family is …",
            arabic = "هَذَا ………\nهَذِهِ ………\nعِنْدِي ………\nعَائِلَتِي ………"
        ),
        HomeworkTask(
            id = "arb-a1-2-hw-write",
            title = "Write by hand",
            text = "Choose three phrases from this lesson and write each one three times in Arabic. Show them to your teacher."
        )
    )
)
