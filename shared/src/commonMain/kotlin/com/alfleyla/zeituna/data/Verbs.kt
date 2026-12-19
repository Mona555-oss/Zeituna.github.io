package com.alfleyla.zeituna.data

/** The two kinds of Arabic the verbs are taught in. */
enum class ArabicKind(val title: String, val id: String) {
    Egyptian("Egyptian", "arz"),
    Fusha("Fusha", "arb")
}

/** Who does it. The order is the order of the forms below. */
enum class Person(val english: String, val note: String, private val egyptian: String, private val fusha: String) {
    I("I", "", "أنا", "أنا"),
    YouMan("you", "to a man", "إنتَ", "أنتَ"),
    YouWoman("you", "to a woman", "إنتي", "أنتِ"),
    He("he", "", "هو", "هو"),
    She("she", "", "هي", "هي"),
    We("we", "", "إحنا", "نحن");

    val label get() = if (note.isEmpty()) english else "$english ($note)"
    fun arabic(kind: ArabicKind) = if (kind == ArabicKind.Egyptian) egyptian else fusha
}

data class VerbForm(val arabic: String, val sound: String)

/** One verb in one kind of Arabic. The dictionary form is the "he" form, as teachers give it. */
data class VerbTable(
    val name: VerbForm,
    val present: List<VerbForm>,
    val past: List<VerbForm>,
    val example: Phrase
)

data class Verb(
    val id: String,
    val meaning: String,
    private val english: Triple<String, String, String>,
    val egyptian: VerbTable,
    val fusha: VerbTable
) {
    fun table(kind: ArabicKind) = if (kind == ArabicKind.Egyptian) egyptian else fusha

    /** Saved when the student finishes the practice of this verb. */
    fun practiceId(kind: ArabicKind) = "verb-$id-${kind.id}"

    /** "she wrote", "you write (to a woman)" */
    fun english(person: Person, past: Boolean): String {
        val (base, withS, pastForm) = english
        val form = when {
            past -> pastForm
            person == Person.He || person == Person.She -> withS
            else -> base
        }
        return "${person.english} $form" + if (person.note.isEmpty()) "" else " (${person.note})"
    }
}

private fun forms(vararg forms: Pair<String, String>) = forms.map { VerbForm(it.first, it.second) }

/** Level A1: present and past only. */
val a1Verbs = listOf(
    Verb(
        id = "love",
        meaning = "to like, to love",
        english = Triple("like", "likes", "liked"),
        egyptian = VerbTable(
            name = VerbForm("يحب", "yiḥibb"),
            present = forms("بحب" to "baḥibb", "بتحب" to "bitḥibb", "بتحبي" to "bitḥibbi", "بيحب" to "biyḥibb", "بتحب" to "bitḥibb", "بنحب" to "binḥibb"),
            past = forms("حبيت" to "ḥabbeet", "حبيت" to "ḥabbeet", "حبيتي" to "ḥabbeeti", "حب" to "ḥabb", "حَبِّت" to "ḥabbit", "حبينا" to "ḥabbeena"),
            example = Phrase("بحب القهوة.", "baḥibb il-’ahwa.", "I like coffee.")
        ),
        fusha = VerbTable(
            name = VerbForm("يُحِبُّ", "yuḥibbu"),
            present = forms("أُحِبُّ" to "uḥibbu", "تُحِبُّ" to "tuḥibbu", "تُحِبِّينَ" to "tuḥibbiina", "يُحِبُّ" to "yuḥibbu", "تُحِبُّ" to "tuḥibbu", "نُحِبُّ" to "nuḥibbu"),
            past = forms("أَحْبَبْتُ" to "aḥbabtu", "أَحْبَبْتَ" to "aḥbabta", "أَحْبَبْتِ" to "aḥbabti", "أَحَبَّ" to "aḥabba", "أَحَبَّتْ" to "aḥabbat", "أَحْبَبْنَا" to "aḥbabna"),
            example = Phrase("أُحِبُّ القَهْوَةَ.", "uḥibbu l-qahwata.", "I like coffee.")
        )
    ),
    Verb(
        id = "go",
        meaning = "to go",
        english = Triple("go", "goes", "went"),
        egyptian = VerbTable(
            name = VerbForm("يروح", "yiruuḥ"),
            present = forms("بروح" to "baruuḥ", "بتروح" to "bitruuḥ", "بتروحي" to "bitruuḥi", "بيروح" to "biyruuḥ", "بتروح" to "bitruuḥ", "بنروح" to "binruuḥ"),
            past = forms("رحت" to "ruḥt", "رحت" to "ruḥt", "رحتي" to "ruḥti", "راح" to "raaḥ", "راحِت" to "raaḥit", "رحنا" to "ruḥna"),
            example = Phrase("بروح الجيم كل يوم.", "baruuḥ il-jim kull yoom.", "I go to the gym every day.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَذْهَبُ", "yadhhabu"),
            present = forms("أَذْهَبُ" to "adhhabu", "تَذْهَبُ" to "tadhhabu", "تَذْهَبِينَ" to "tadhhabiina", "يَذْهَبُ" to "yadhhabu", "تَذْهَبُ" to "tadhhabu", "نَذْهَبُ" to "nadhhabu"),
            past = forms("ذَهَبْتُ" to "dhahabtu", "ذَهَبْتَ" to "dhahabta", "ذَهَبْتِ" to "dhahabti", "ذَهَبَ" to "dhahaba", "ذَهَبَتْ" to "dhahabat", "ذَهَبْنَا" to "dhahabna"),
            example = Phrase("أَذْهَبُ إِلَى السُّوقِ كُلَّ يَوْمٍ.", "adhhabu ila s-suuqi kulla yawm.", "I go to the market every day.")
        )
    ),
    Verb(
        id = "write",
        meaning = "to write",
        english = Triple("write", "writes", "wrote"),
        egyptian = VerbTable(
            name = VerbForm("يكتب", "yiktib"),
            present = forms("بكتب" to "baktib", "بتكتب" to "bitiktib", "بتكتبي" to "bitiktibi", "بيكتب" to "biyiktib", "بتكتب" to "bitiktib", "بنكتب" to "biniktib"),
            past = forms("كتبت" to "katabt", "كتبت" to "katabt", "كتبتي" to "katabti", "كتب" to "katab", "كَتَبِت" to "katabit", "كتبنا" to "katabna"),
            example = Phrase("بكتب رسالة لصاحبتي.", "baktib risaala l-saḥbiti.", "I am writing a message to my friend.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَكْتُبُ", "yaktubu"),
            present = forms("أَكْتُبُ" to "aktubu", "تَكْتُبُ" to "taktubu", "تَكْتُبِينَ" to "taktubiina", "يَكْتُبُ" to "yaktubu", "تَكْتُبُ" to "taktubu", "نَكْتُبُ" to "naktubu"),
            past = forms("كَتَبْتُ" to "katabtu", "كَتَبْتَ" to "katabta", "كَتَبْتِ" to "katabti", "كَتَبَ" to "kataba", "كَتَبَتْ" to "katabat", "كَتَبْنَا" to "katabna"),
            example = Phrase("أَكْتُبُ رِسَالَةً إِلَى صَدِيقَتِي.", "aktubu risaalatan ila sadiiqati.", "I am writing a letter to my friend.")
        )
    ),
    Verb(
        id = "drink",
        meaning = "to drink",
        english = Triple("drink", "drinks", "drank"),
        egyptian = VerbTable(
            name = VerbForm("يشرب", "yishrab"),
            present = forms("بشرب" to "bashrab", "بتشرب" to "bitishrab", "بتشربي" to "bitishrabi", "بيشرب" to "biyishrab", "بتشرب" to "bitishrab", "بنشرب" to "binishrab"),
            past = forms("شربت" to "shiribt", "شربت" to "shiribt", "شربتي" to "shiribti", "شرب" to "shirib", "شِرْبِت" to "shirbit", "شربنا" to "shiribna"),
            example = Phrase("بشرب شاي الصبح.", "bashrab shaay is-subḥ.", "I drink tea in the morning.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَشْرَبُ", "yashrabu"),
            present = forms("أَشْرَبُ" to "ashrabu", "تَشْرَبُ" to "tashrabu", "تَشْرَبِينَ" to "tashrabiina", "يَشْرَبُ" to "yashrabu", "تَشْرَبُ" to "tashrabu", "نَشْرَبُ" to "nashrabu"),
            past = forms("شَرِبْتُ" to "sharibtu", "شَرِبْتَ" to "sharibta", "شَرِبْتِ" to "sharibti", "شَرِبَ" to "shariba", "شَرِبَتْ" to "sharibat", "شَرِبْنَا" to "sharibna"),
            example = Phrase("أَشْرَبُ الشَّايَ فِي الصَّبَاحِ.", "ashrabu sh-shaaya fi s-sabaaḥ.", "I drink tea in the morning.")
        )
    ),
    Verb(
        id = "eat",
        meaning = "to eat",
        english = Triple("eat", "eats", "ate"),
        egyptian = VerbTable(
            name = VerbForm("ياكل", "yaakul"),
            present = forms("باكل" to "baakul", "بتاكل" to "btaakul", "بتاكلي" to "btaakli", "بياكل" to "byaakul", "بتاكل" to "btaakul", "بناكل" to "bnaakul"),
            past = forms("كلت" to "kalt", "كلت" to "kalt", "كلتي" to "kalti", "كل" to "kal", "كَلِت" to "kalit", "كلنا" to "kalna"),
            example = Phrase("باكل سمك كل أسبوع.", "baakul samak kull usbuuʿ.", "I eat fish every week.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَأْكُلُ", "ya’kulu"),
            present = forms("آكُلُ" to "aakulu", "تَأْكُلُ" to "ta’kulu", "تَأْكُلِينَ" to "ta’kuliina", "يَأْكُلُ" to "ya’kulu", "تَأْكُلُ" to "ta’kulu", "نَأْكُلُ" to "na’kulu"),
            past = forms("أَكَلْتُ" to "akaltu", "أَكَلْتَ" to "akalta", "أَكَلْتِ" to "akalti", "أَكَلَ" to "akala", "أَكَلَتْ" to "akalat", "أَكَلْنَا" to "akalna"),
            example = Phrase("آكُلُ السَّمَكَ كُلَّ أُسْبُوعٍ.", "aakulu s-samaka kulla usbuuʿ.", "I eat fish every week.")
        )
    ),
    Verb(
        id = "wake",
        meaning = "to wake up",
        english = Triple("wake up", "wakes up", "woke up"),
        egyptian = VerbTable(
            name = VerbForm("يصحى", "yisḥa"),
            present = forms("بصحى" to "basḥa", "بتصحى" to "bitisḥa", "بتصحي" to "bitisḥi", "بيصحى" to "biyisḥa", "بتصحى" to "bitisḥa", "بنصحى" to "binisḥa"),
            past = forms("صحيت" to "siḥiit", "صحيت" to "siḥiit", "صحيتي" to "siḥiiti", "صحي" to "siḥi", "صِحْيِت" to "siḥyit", "صحينا" to "siḥiina"),
            example = Phrase("بصحى الساعة سبعة.", "basḥa is-saaʿa sabʿa.", "I wake up at seven o’clock.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَسْتَيْقِظُ", "yastayqizu"),
            present = forms("أَسْتَيْقِظُ" to "astayqizu", "تَسْتَيْقِظُ" to "tastayqizu", "تَسْتَيْقِظِينَ" to "tastayqiziina", "يَسْتَيْقِظُ" to "yastayqizu", "تَسْتَيْقِظُ" to "tastayqizu", "نَسْتَيْقِظُ" to "nastayqizu"),
            past = forms("اِسْتَيْقَظْتُ" to "istayqaztu", "اِسْتَيْقَظْتَ" to "istayqazta", "اِسْتَيْقَظْتِ" to "istayqazti", "اِسْتَيْقَظَ" to "istayqaza", "اِسْتَيْقَظَتْ" to "istayqazat", "اِسْتَيْقَظْنَا" to "istayqazna"),
            example = Phrase("أَسْتَيْقِظُ فِي السَّاعَةِ السَّابِعَةِ.", "astayqizu fi s-saaʿati s-saabiʿa.", "I wake up at seven o’clock.")
        )
    ),
    Verb(
        id = "take",
        meaning = "to take",
        english = Triple("take", "takes", "took"),
        egyptian = VerbTable(
            name = VerbForm("ياخد", "yaakhud"),
            present = forms("باخد" to "baakhud", "بتاخد" to "btaakhud", "بتاخدي" to "btaakhdi", "بياخد" to "byaakhud", "بتاخد" to "btaakhud", "بناخد" to "bnaakhud"),
            past = forms("خدت" to "khadt", "خدت" to "khadt", "خدتي" to "khadti", "خد" to "khad", "خَدِت" to "khadit", "خدنا" to "khadna"),
            example = Phrase("باخد دش كل يوم.", "baakhud dushsh kull yoom.", "I take a shower every day.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَأْخُذُ", "ya’khudhu"),
            present = forms("آخُذُ" to "aakhudhu", "تَأْخُذُ" to "ta’khudhu", "تَأْخُذِينَ" to "ta’khudhiina", "يَأْخُذُ" to "ya’khudhu", "تَأْخُذُ" to "ta’khudhu", "نَأْخُذُ" to "na’khudhu"),
            past = forms("أَخَذْتُ" to "akhadhtu", "أَخَذْتَ" to "akhadhta", "أَخَذْتِ" to "akhadhti", "أَخَذَ" to "akhadha", "أَخَذَتْ" to "akhadhat", "أَخَذْنَا" to "akhadhna"),
            example = Phrase("آخُذُ الكِتَابَ مَعِي.", "aakhudhu l-kitaaba maʿi.", "I take the book with me.")
        )
    ),
    Verb(
        id = "goout",
        meaning = "to go out",
        english = Triple("go out", "goes out", "went out"),
        egyptian = VerbTable(
            name = VerbForm("يخرج", "yukhrug"),
            present = forms("بخرج" to "bakhrug", "بتخرج" to "bitukhrug", "بتخرجي" to "bitukhrugi", "بيخرج" to "biyukhrug", "بتخرج" to "bitukhrug", "بنخرج" to "binukhrug"),
            past = forms("خرجت" to "kharagt", "خرجت" to "kharagt", "خرجتي" to "kharagti", "خرج" to "kharag", "خَرَجِت" to "kharagit", "خرجنا" to "kharagna"),
            example = Phrase("بخرج مع صحابي.", "bakhrug maʿa suḥaabi.", "I go out with my friends.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَخْرُجُ", "yakhruju"),
            present = forms("أَخْرُجُ" to "akhruju", "تَخْرُجُ" to "takhruju", "تَخْرُجِينَ" to "takhrujiina", "يَخْرُجُ" to "yakhruju", "تَخْرُجُ" to "takhruju", "نَخْرُجُ" to "nakhruju"),
            past = forms("خَرَجْتُ" to "kharajtu", "خَرَجْتَ" to "kharajta", "خَرَجْتِ" to "kharajti", "خَرَجَ" to "kharaja", "خَرَجَتْ" to "kharajat", "خَرَجْنَا" to "kharajna"),
            example = Phrase("أَخْرُجُ مَعَ أَصْدِقَائِي.", "akhruju maʿa asdiqaa’i.", "I go out with my friends.")
        )
    ),
    Verb(
        id = "read",
        meaning = "to read",
        english = Triple("read", "reads", "read"),
        egyptian = VerbTable(
            name = VerbForm("يقرا", "yi’ra"),
            present = forms("بقرا" to "ba’ra", "بتقرا" to "biti’ra", "بتقري" to "biti’ri", "بيقرا" to "biyi’ra", "بتقرا" to "biti’ra", "بنقرا" to "bini’ra"),
            past = forms("قريت" to "’areet", "قريت" to "’areet", "قريتي" to "’areeti", "قرا" to "’ara", "قَرِت" to "’arit", "قرينا" to "’areena"),
            example = Phrase("بقرا كتاب جديد.", "ba’ra kitaab gidiid.", "I am reading a new book.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَقْرَأُ", "yaqra’u"),
            present = forms("أَقْرَأُ" to "aqra’u", "تَقْرَأُ" to "taqra’u", "تَقْرَئِينَ" to "taqra’iina", "يَقْرَأُ" to "yaqra’u", "تَقْرَأُ" to "taqra’u", "نَقْرَأُ" to "naqra’u"),
            past = forms("قَرَأْتُ" to "qara’tu", "قَرَأْتَ" to "qara’ta", "قَرَأْتِ" to "qara’ti", "قَرَأَ" to "qara’a", "قَرَأَتْ" to "qara’at", "قَرَأْنَا" to "qara’na"),
            example = Phrase("أَقْرَأُ كِتَابًا جَدِيدًا.", "aqra’u kitaaban jadiidan.", "I am reading a new book.")
        )
    ),
    Verb(
        id = "do",
        meaning = "to do",
        english = Triple("do", "does", "did"),
        egyptian = VerbTable(
            name = VerbForm("يعمل", "yiʿmil"),
            present = forms("بعمل" to "baʿmil", "بتعمل" to "bitiʿmil", "بتعملي" to "bitiʿmili", "بيعمل" to "biyiʿmil", "بتعمل" to "bitiʿmil", "بنعمل" to "biniʿmil"),
            past = forms("عملت" to "ʿamalt", "عملت" to "ʿamalt", "عملتي" to "ʿamalti", "عمل" to "ʿamal", "عَمَلِت" to "ʿamalit", "عملنا" to "ʿamalna"),
            example = Phrase("بعمل الواجب.", "baʿmil il-waagib.", "I am doing the homework.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَفْعَلُ", "yafʿalu"),
            present = forms("أَفْعَلُ" to "afʿalu", "تَفْعَلُ" to "tafʿalu", "تَفْعَلِينَ" to "tafʿaliina", "يَفْعَلُ" to "yafʿalu", "تَفْعَلُ" to "tafʿalu", "نَفْعَلُ" to "nafʿalu"),
            past = forms("فَعَلْتُ" to "faʿaltu", "فَعَلْتَ" to "faʿalta", "فَعَلْتِ" to "faʿalti", "فَعَلَ" to "faʿala", "فَعَلَتْ" to "faʿalat", "فَعَلْنَا" to "faʿalna"),
            example = Phrase("مَاذَا تَفْعَلُ الآنَ؟", "maadha tafʿalu l-aan?", "What are you doing now?")
        )
    ),
    Verb(
        id = "sleep",
        meaning = "to sleep",
        english = Triple("sleep", "sleeps", "slept"),
        egyptian = VerbTable(
            name = VerbForm("ينام", "yinaam"),
            present = forms("بنام" to "banaam", "بتنام" to "bitnaam", "بتنامي" to "bitnaami", "بينام" to "biynaam", "بتنام" to "bitnaam", "بننام" to "binnaam"),
            past = forms("نمت" to "nimt", "نمت" to "nimt", "نمتي" to "nimti", "نام" to "naam", "نامِت" to "naamit", "نمنا" to "nimna"),
            example = Phrase("بنام بدري.", "banaam badri.", "I go to sleep early.")
        ),
        fusha = VerbTable(
            name = VerbForm("يَنَامُ", "yanaamu"),
            present = forms("أَنَامُ" to "anaamu", "تَنَامُ" to "tanaamu", "تَنَامِينَ" to "tanaamiina", "يَنَامُ" to "yanaamu", "تَنَامُ" to "tanaamu", "نَنَامُ" to "nanaamu"),
            past = forms("نِمْتُ" to "nimtu", "نِمْتَ" to "nimta", "نِمْتِ" to "nimti", "نَامَ" to "naama", "نَامَتْ" to "naamat", "نِمْنَا" to "nimna"),
            example = Phrase("أَنَامُ مُبَكِّرًا.", "anaamu mubakkiran.", "I go to sleep early.")
        )
    )
)
