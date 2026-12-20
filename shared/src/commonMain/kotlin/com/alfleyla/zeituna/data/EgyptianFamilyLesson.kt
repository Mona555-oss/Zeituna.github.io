package com.alfleyla.zeituna.data

private val whoMan = Phrase("مين ده؟", "miin da?", "Who is this? (a man)")
private val whoWoman = Phrase("مين دي؟", "miin di?", "Who is this? (a woman)")
private val thisIsDad = Phrase("ده بابا", "da baaba", "This is my dad")
private val thisIsMum = Phrase("دي ماما", "di maama", "This is my mum")
private val brother = Phrase("أخويا", "akhuuya", "my brother")
private val sister = Phrase("أختي", "ukhti", "my sister")
private val husband = Phrase("جوزي", "goozi", "my husband")
private val wife = Phrase("مراتي", "miraati", "my wife")
private val son = Phrase("ابني", "ibni", "my son")
private val daughter = Phrase("بنتي", "binti", "my daughter")
private val siblingsMan = Phrase("عندَك إخوات؟", "ʿandak ikhwaat?", "Do you have brothers or sisters? (to a man)")
private val siblingsWoman = Phrase("عندِك إخوات؟", "ʿandik ikhwaat?", "Do you have brothers or sisters? (to a woman)")
private val haveSiblings = Phrase("عندي أخ وأخت", "ʿandi akh w-ukht", "I have a brother and a sister")
private val noSiblings = Phrase("معنديش إخوات", "maʿandiish ikhwaat", "I have no brothers or sisters")
private val bigFamily = Phrase("عيلتي كبيرة", "ʿilti kibiira", "My family is big")
private val smallFamily = Phrase("عيلتي صغيرة", "ʿilti sughayyara", "My family is small")

internal val egyptianFamilyLesson = CourseLesson(
    id = "arz-a1-2",
    number = 2,
    title = "ʿIlti: My family",
    summary = "Show who is in your family and ask about someone else’s.",
    phrases = listOf(
        whoMan, whoWoman, thisIsDad, thisIsMum, brother, sister, husband, wife, son, daughter,
        siblingsMan, siblingsWoman, haveSiblings, noSiblings, bigFamily, smallFamily
    ),
    dialogueTitle = "Looking at a photo",
    dialogue = listOf(
        DialogueLine("Lucía", Phrase("مين دي يا زيتونة؟", "miin di ya Zeituna?", "Who is this, Zeituna?")),
        DialogueLine("Zeituna", Phrase("دي ماما، وده بابا.", "di maama, w-da baaba.", "This is my mum, and this is my dad.")),
        DialogueLine("Lucía", Phrase("عندِك إخوات؟", "ʿandik ikhwaat?", "Do you have brothers or sisters?")),
        DialogueLine("Zeituna", Phrase("أيوه، عندي أخ وأخت. وإنتي؟", "aywa, ʿandi akh w-ukht. w-inti?", "Yes, I have a brother and a sister. And you?")),
        DialogueLine("Lucía", Phrase("لأ، معنديش إخوات. عيلتي صغيرة.", "la’, maʿandiish ikhwaat. ʿilti sughayyara.", "No, I have no brothers or sisters. My family is small.")),
        DialogueLine("Zeituna", Phrase("أنا عيلتي كبيرة، زي شجرة الزيتون!", "ana ʿilti kibiira, zayy shagarit iz-zatuun!", "My family is big, like the olive tree!"))
    ),
    pairs = listOf(brother, sister, son, daughter, thisIsMum, bigFamily),
    situations = listOf(
        SituationQuestion("You see a man in a photo. Ask who he is.", listOf(whoMan, whoWoman, thisIsDad)),
        SituationQuestion("You see a woman in a photo. Ask who she is.", listOf(whoWoman, whoMan, thisIsMum)),
        SituationQuestion("You show a photo of your mother.", listOf(thisIsMum, thisIsDad, whoWoman)),
        SituationQuestion("You want to know if Karim has brothers or sisters.", listOf(siblingsMan, siblingsWoman, haveSiblings)),
        SituationQuestion("You want to know if Mona has brothers or sisters.", listOf(siblingsWoman, siblingsMan, noSiblings)),
        SituationQuestion("You are an only child. Someone asks about your brothers and sisters.", listOf(noSiblings, haveSiblings, bigFamily))
    ),
    wordOrder = listOf(
        WordOrderQuestion("This is my sister, and this is my brother.", listOf("دي", "أختي،", "وده", "أخويا.")),
        WordOrderQuestion("Do you have brothers or sisters, Karim?", listOf("عندَك", "إخوات", "يا", "كريم؟")),
        WordOrderQuestion("I have a brother and a sister.", listOf("عندي", "أخ", "وأخت.")),
        WordOrderQuestion("My family is big. And you? (to a woman)", listOf("عيلتي", "كبيرة.", "وإنتي؟"))
    ),
    homework = listOf(
        HomeworkTask(
            id = "arz-a1-2-hw-record",
            title = "Record yourself",
            text = "Make a voice message of 20 seconds about your family: who they are, and if your family is big or small. Play it to your teacher in your next lesson."
        ),
        HomeworkTask(
            id = "arz-a1-2-hw-read",
            title = "Complete and read aloud",
            text = "Write about your own family, then read it three times. The lines say: This is (a man) …, This is (a woman) …, I have …, My family is …",
            arabic = "ده ………\nدي ………\nعندي ………\nعيلتي ………"
        ),
        HomeworkTask(
            id = "arz-a1-2-hw-listen",
            title = "Listen again",
            text = "Play the track your teacher chose once a day. Notice one more word each time.",
            recording = kallimniModule1
        )
    )
)
