package com.serenetype.keyboard.data

import java.util.Locale

internal object DictionaryTables {
    internal val SUPPORTED_LANGS = listOf(
            "en", "ru", "uk", "es", "fr", "de", "pt", "it", "ar", "hi", "zh",
            "pl", "cs", "sk", "bg", "sr", "nl", "sv", "no", "da", "fi",
            "tr", "ro", "hu", "he", "fa", "id", "ms", "vi", "el"
        )
    internal const val MAX_EXT_WORDS = 80_000
    internal const val STAGING_PROMOTE_THRESHOLD = 3
    internal val SPACE_ADJACENT_CHARS = setOf('v', 'b', 'n', 'm', 'c', 'с', 'м', 'и', 'т', 'ь', 'ю')

    internal val ENGLISH_CONTRACTIONS: Map<String, String> = hashMapOf(
            "im" to "I'm",
            "ive" to "I've",
            "youre" to "you're",
            "youve" to "you've",
            "youll" to "you'll",
            "youd" to "you'd",
            "hes" to "he's",
            "hed" to "he'd",
            "shes" to "she's",
            "theyre" to "they're",
            "theyve" to "they've",
            "theyll" to "they'll",
            "theyd" to "they'd",
            "weve" to "we've",
            "thats" to "that's",
            "thatll" to "that'll",
            "thatd" to "that'd",
            "whats" to "what's",
            "whatll" to "what'll",
            "whatve" to "what've",
            "whos" to "who's",
            "whod" to "who'd",
            "wholl" to "who'll",
            "whove" to "who've",
            "wheres" to "where's",
            "whens" to "when's",
            "whys" to "why's",
            "hows" to "how's",
            "theres" to "there's",
            "therell" to "there'll",
            "thered" to "there'd",
            "heres" to "here's",
            "herell" to "here'll",
            "dont" to "don't",
            "doesnt" to "doesn't",
            "didnt" to "didn't",
            "isnt" to "isn't",
            "arent" to "aren't",
            "wasnt" to "wasn't",
            "werent" to "weren't",
            "havent" to "haven't",
            "hasnt" to "hasn't",
            "hadnt" to "hadn't",
            "wont" to "won't",
            "wouldnt" to "wouldn't",
            "couldnt" to "couldn't",
            "shouldnt" to "shouldn't",
            "cant" to "can't",
            "mustnt" to "mustn't",
            "mightnt" to "mightn't",
            "neednt" to "needn't",
            "shant" to "shan't",
            "aint" to "ain't",
            "yall" to "y'all",
            "maam" to "ma'am",
            "oclock" to "o'clock",
            "itll" to "it'll",
            "itd" to "it'd",
            "couldve" to "could've",
            "wouldve" to "would've",
            "shouldve" to "should've",
            "mightve" to "might've",
            "mustve" to "must've"
        )

    internal val ENGLISH_AMBIGUOUS_CONTRACTIONS: Map<String, String> = hashMapOf(
            "its" to "it's",
            "shell" to "she'll",
            "shed" to "she'd",
            "hell" to "he'll",
            "well" to "we'll",
            "were" to "we're",
            "wed" to "we'd",
            "ill" to "I'll",
            "id" to "I'd",
            "lets" to "let's"
        )

    internal val ENGLISH_CONTRACTION_FORMS: Set<String> = HashSet<String>(96).apply {
            ENGLISH_CONTRACTIONS.values.forEach { add(it.lowercase(Locale.ROOT)) }
            ENGLISH_AMBIGUOUS_CONTRACTIONS.values.forEach { add(it.lowercase(Locale.ROOT)) }
        }

    internal val RUSSIAN_HYPHENATED: Map<String, String> = hashMapOf(
            "чтото" to "что-то",
            "ктото" to "кто-то",
            "гдето" to "где-то",
            "както" to "как-то",
            "зачемто" to "зачем-то",
            "почемуто" to "почему-то",
            "когдато" to "когда-то",
            "кудато" to "куда-то",
            "откудато" to "откуда-то",
            "какойто" to "какой-то",
            "какаято" to "какая-то",
            "какоето" to "какое-то",
            "какието" to "какие-то",
            "всетаки" to "всё-таки",
            "всётаки" to "всё-таки",
            "изза" to "из-за",
            "изпод" to "из-под",
            "помоему" to "по-моему",
            "потвоему" to "по-твоему",
            "посвоему" to "по-своему",
            "попрежнему" to "по-прежнему",
            "вопервых" to "во-первых",
            "вовторых" to "во-вторых",
            "втретьих" to "в-третьих"
        )

    internal val ONE_LETTER_WORDS: Map<String, Set<String>> = mapOf(
            "en" to setOf("i", "a"),
            "ru" to setOf("я", "в", "и", "с", "к", "у", "о", "а"),
            "uk" to setOf("я", "в", "і", "з", "у", "о", "а"),
            "es" to setOf("y", "o", "a", "e", "u"),
            "fr" to setOf("à", "y", "a"),
            "pt" to setOf("e", "o", "a", "é"),
            "it" to setOf("e", "è", "o", "a", "i"),
            "pl" to setOf("i", "w", "z", "o", "a", "u"),
            "cs" to setOf("v", "z", "k", "s", "u", "o", "i", "a"),
            "sk" to setOf("v", "z", "k", "s", "u", "o", "i", "a"),
            "ro" to setOf("o", "a", "e", "i"),
            "hu" to setOf("a"),
            "nl" to setOf("u"),
            "sv" to setOf("i", "ö", "å"),
            "no" to setOf("i", "å"),
            "da" to setOf("i", "å"),
            "tr" to setOf("o"),
            "ar" to setOf("و", "ف", "ب", "ل", "ك"),
            "he" to setOf("ו", "ב", "ל", "מ", "כ", "ה", "ש"),
            "fa" to setOf("و", "ب", "ز")
        )

    internal val LANGUAGE_DIACRITIC_FIXES: Map<String, Map<String, String>> = mapOf(
            "es" to hashMapOf(
                "tambien" to "también", "ademas" to "además", "despues" to "después",
                "facil" to "fácil", "dificil" to "difícil", "rapido" to "rápido",
                "telefono" to "teléfono", "numero" to "número", "musica" to "música",
                "ingles" to "inglés", "espanol" to "español", "manana" to "mañana",
                "dias" to "días", "adios" to "adiós", "perdon" to "perdón",
                "corazon" to "corazón", "informacion" to "información", "aqui" to "aquí"
            ),
            "fr" to hashMapOf(
                "cest" to "c'est", "jai" to "j'ai", "nest" to "n'est", "quil" to "qu'il",
                "quelle" to "qu'elle", "quon" to "qu'on", "aujourdhui" to "aujourd'hui",
                "daccord" to "d'accord", "quelquun" to "quelqu'un", "jetaime" to "je t'aime",
                "sil" to "s'il", "tres" to "très", "etre" to "être", "francais" to "français",
                "deja" to "déjà", "voila" to "voilà", "apres" to "après", "numero" to "numéro"
            ),
            "de" to hashMapOf(
                "fur" to "für", "uber" to "über", "konnen" to "können", "mussen" to "müssen",
                "mochte" to "möchte", "schon" to "schön", "groß" to "groß", "gruße" to "grüße",
                "tschuss" to "tschüss", "naturlich" to "natürlich", "spater" to "später",
                "gluck" to "glück", "ubung" to "übung", "offnen" to "öffnen"
            ),
            "pt" to hashMapOf(
                "nao" to "não", "voce" to "você", "voces" to "vocês", "tambem" to "também",
                "entao" to "então", "ate" to "até", "ja" to "já", "so" to "só",
                "coracao" to "coração", "informacao" to "informação", "amanha" to "amanhã",
                "portugues" to "português", "ingles" to "inglês", "otimo" to "ótimo",
                "facil" to "fácil", "dificil" to "difícil", "musica" to "música"
            ),
            "it" to hashMapOf(
                "perche" to "perché", "piu" to "più", "puo" to "può", "cosi" to "così",
                "cioe" to "cioè", "gia" to "già", "ce" to "c'è", "lho" to "l'ho",
                "citta" to "città", "universita" to "università", "caffe" to "caffè",
                "lunedi" to "lunedì", "martedi" to "martedì", "mercoledi" to "mercoledì",
                "giovedi" to "giovedì", "venerdi" to "venerdì"
            ),
            "pl" to hashMapOf(
                "tez" to "też", "juz" to "już", "moze" to "może", "wlasnie" to "właśnie",
                "dzieki" to "dzięki", "dziekuje" to "dziękuję", "prosze" to "proszę",
                "czesc" to "cześć", "dzisiaj" to "dzisiaj", "zolty" to "żółty",
                "zrobic" to "zrobić", "miec" to "mieć", "byc" to "być", "ktory" to "który"
            ),
            "tr" to hashMapOf(
                "tesekkur" to "teşekkür", "simdi" to "şimdi", "guzel" to "güzel",
                "degil" to "değil", "cunku" to "çünkü", "cok" to "çok",
                "gorusuruz" to "görüşürüz", "nasilsin" to "nasılsın", "iyiyim" to "iyiyim",
                "turkiye" to "türkiye", "istanbul" to "istanbul", "lutfen" to "lütfen"
            ),
            "cs" to hashMapOf(
                "protoze" to "protože", "kdyz" to "když", "uz" to "už", "muzu" to "můžu",
                "dekuju" to "děkuju", "dekuji" to "děkuji", "prosim" to "prosím",
                "dobry" to "dobrý", "vitej" to "vítej", "spatne" to "špatně", "dobre" to "dobře"
            ),
            "ro" to hashMapOf(
                "multumesc" to "mulțumesc", "buna" to "bună", "maine" to "mâine",
                "astazi" to "astăzi", "romania" to "românia", "pentru" to "pentru",
                "si" to "și", "ca" to "că", "sa" to "să"
            )
        )

    internal val EN_TO_RU_LAYOUT: Map<Char, Char> = hashMapOf(
            'q' to 'й', 'w' to 'ц', 'e' to 'у', 'r' to 'к', 't' to 'е', 'y' to 'н',
            'u' to 'г', 'i' to 'ш', 'o' to 'щ', 'p' to 'з', '[' to 'х', ']' to 'ъ',
            'a' to 'ф', 's' to 'ы', 'd' to 'в', 'f' to 'а', 'g' to 'п', 'h' to 'р',
            'j' to 'о', 'k' to 'л', 'l' to 'д', ';' to 'ж', '\'' to 'э',
            'z' to 'я', 'x' to 'ч', 'c' to 'с', 'v' to 'м', 'b' to 'и', 'n' to 'т',
            'm' to 'ь', ',' to 'б', '.' to 'ю'
        )
    internal val RU_TO_EN_LAYOUT: Map<Char, Char> = HashMap<Char, Char>(40).apply {
            EN_TO_RU_LAYOUT.forEach { (en, ru) -> put(ru, en) }
        }

        internal fun translitWrongLayout(lowerWord: String, sourceLang: String): Pair<String, String>? {
            if (lowerWord.length < 3) return null
            return when (sourceLang) {
                "en" -> {
                    val sb = StringBuilder(lowerWord.length)
                    for (c in lowerWord) {
                        val mapped = EN_TO_RU_LAYOUT[c] ?: return null
                        sb.append(mapped)
                    }
                    sb.toString() to "ru"
                }
                "ru" -> {
                    val sb = StringBuilder(lowerWord.length)
                    for (c in lowerWord) {
                        val mapped = RU_TO_EN_LAYOUT[c] ?: return null
                        sb.append(mapped)
                    }
                    sb.toString() to "en"
                }
                else -> null
            }
        }

        internal fun isWordChar(c: Char): Boolean {
            if (c.isLetter()) return true
            val t = Character.getType(c)
            return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()
        }

        internal fun isValidWordToken(w: String): Boolean {
            if (w.isEmpty()) return false
            for (i in w.indices) {
                val c = w[i]
                if (!isWordChar(c)) {
                    if ((c != '\'' && c != '’') || i == 0 || i == w.lastIndex) return false
                }
            }
            return true
        }

    internal val SEEDED_BIGRAMS: Map<String, Map<String, Set<String>>> = mapOf(
            "es" to mapOf(
                "buenos" to setOf("días"),
                "buenas" to setOf("tardes", "noches"),
                "cómo" to setOf("estás", "está", "va"),
                "por" to setOf("favor", "eso", "qué", "ejemplo"),
                "muchas" to setOf("gracias"),
                "hasta" to setOf("luego", "mañana", "pronto"),
                "te" to setOf("quiero", "amo", "llamo")
            ),
            "fr" to mapOf(
                "comment" to setOf("ça", "allez-vous", "vas-tu"),
                "s'il" to setOf("vous", "te"),
                "merci" to setOf("beaucoup", "bien"),
                "bonne" to setOf("journée", "soirée", "nuit"),
                "à" to setOf("bientôt", "demain", "plus"),
                "tout" to setOf("va", "le"),
                "je" to setOf("suis", "t'aime", "vais")
            ),
            "de" to mapOf(
                "guten" to setOf("morgen", "tag", "abend"),
                "gute" to setOf("nacht", "besserung"),
                "wie" to setOf("geht", "spät", "viel"),
                "mir" to setOf("geht"),
                "alles" to setOf("klar", "gute"),
                "bis" to setOf("bald", "morgen", "dann"),
                "vielen" to setOf("dank")
            ),
            "pt" to mapOf(
                "bom" to setOf("dia"),
                "boa" to setOf("tarde", "noite"),
                "tudo" to setOf("bem", "bom"),
                "por" to setOf("favor", "que", "isso"),
                "muito" to setOf("obrigado", "obrigada", "bem"),
                "até" to setOf("logo", "amanhã", "mais"),
                "eu" to setOf("te", "amo", "estou")
            ),
            "it" to mapOf(
                "come" to setOf("stai", "va"),
                "tutto" to setOf("bene", "ok"),
                "per" to setOf("favore", "piacere"),
                "grazie" to setOf("mille", "molto"),
                "a" to setOf("presto", "domani", "dopo"),
                "ti" to setOf("amo", "voglio"),
                "buona" to setOf("giornata", "sera", "notte")
            ),
            "ar" to mapOf(
                "صباح" to setOf("الخير", "النور"),
                "مساء" to setOf("الخير", "النور"),
                "كيف" to setOf("حالك", "الحال"),
                "مع" to setOf("السلامة"),
                "شكرا" to setOf("لك", "جزيلا"),
                "من" to setOf("فضلك"),
                "الحمد" to setOf("لله")
            ),
            "hi" to mapOf(
                "शुभ" to setOf("प्रभात", "रात्रि"),
                "कैसे" to setOf("हैं", "हो"),
                "मैं" to setOf("ठीक"),
                "बहुत" to setOf("बढ़िया", "अच्छा"),
                "फिर" to setOf("मिलेंगे"),
                "क्या" to setOf("हाल", "है")
            ),
            "ru" to mapOf(
                "доброе" to setOf("утро"),
                "добрый" to setOf("день", "вечер"),
                "доброй" to setOf("ночи"),
                "спокойной" to setOf("ночи"),
                "как" to setOf("дела", "ты", "вы", "жизнь", "можно", "так"),
                "привет" to setOf("как", "что", "ты"),
                "спасибо" to setOf("большое", "за", "тебе", "вам"),
                "в" to setOf("общем", "целом", "итоге", "принципе", "самом"),
                "на" to setOf("самом", "деле", "работу", "работе", "связи"),
                "по" to setOf("поводу", "этому", "поэтому", "сути"),
                "всё" to setOf("хорошо", "будет", "равно", "норм", "окей"),
                "все" to setOf("хорошо", "будет", "равно", "нормально"),
                "до" to setOf("встречи", "завтра", "связи"),
                "у" to setOf("меня", "тебя", "нас", "вас", "него", "неё"),
                "что" to setOf("ты", "это", "нового", "случилось", "делать"),
                "я" to setOf("тебя", "тоже", "не", "уже", "сейчас", "думаю", "хочу"),
                "не" to setOf("знаю", "могу", "хочу", "буду", "надо"),
                "можно" to setOf("ли", "будет", "посмотреть", "сделать"),
                "если" to setOf("что", "бы", "ты", "есть", "надо"),
                "пока" to setOf("что", "не", "нет"),
                "ничего" to setOf("себе", "страшного", "не")
            ),
            "en" to mapOf(
                "good" to setOf("morning", "afternoon", "evening", "night", "job", "luck"),
                "thank" to setOf("you"),
                "thanks" to setOf("for", "a", "so"),
                "how" to setOf("are", "is", "was", "about", "much", "many"),
                "see" to setOf("you", "ya"),
                "on" to setOf("the", "my", "your", "time", "way"),
                "in" to setOf("the", "a", "my", "this", "fact"),
                "of" to setOf("the", "course", "this", "all"),
                "for" to setOf("you", "me", "the", "sure"),
                "i" to setOf("am", "have", "will", "think", "know", "want", "need", "love"),
                "i'm" to setOf("not", "sure", "good", "on", "sorry"),
                "what" to setOf("are", "is", "about", "do", "you"),
                "do" to setOf("you", "not", "it", "this"),
                "let" to setOf("me", "us", "know"),
                "talk" to setOf("to", "soon", "later")
            ),
            "uk" to mapOf(
                "доброго" to setOf("ранку", "дня", "вечора"),
                "як" to setOf("справи", "ти", "ви", "життя", "можна"),
                "дякую" to setOf("тобі", "вам", "за", "дуже"),
                "привіт" to setOf("як", "що", "ти"),
                "на" to setOf("жаль", "справді", "роботу", "зв'язку"),
                "все" to setOf("добре", "буде", "окей", "нормально"),
                "до" to setOf("зустрічі", "завтра", "речі"),
                "у" to setOf("мене", "тебе", "нас", "вас"),
                "я" to setOf("теж", "не", "вже", "зараз", "думаю")
            )
        )

    internal val SEEDED_TRIGRAMS: Map<String, Map<String, Set<String>>> = mapOf(
            "ru" to mapOf(
                "как у" to setOf("тебя", "вас", "него", "неё"),
                "у меня" to setOf("всё", "все", "есть", "нет", "тоже"),
                "на самом" to setOf("деле"),
                "в любом" to setOf("случае"),
                "в общем" to setOf("и", "всё", "да"),
                "спокойной ночи" to setOf("сладких"),
                "доброе утро" to setOf("как"),
                "я не" to setOf("знаю", "могу", "хочу", "буду", "понял"),
                "что ты" to setOf("делаешь", "думаешь", "хочешь")
            ),
            "en" to mapOf(
                "how are" to setOf("you", "things", "they"),
                "thank you" to setOf("so", "very", "for"),
                "see you" to setOf("soon", "later", "tomorrow"),
                "on my" to setOf("way"),
                "let me" to setOf("know", "see"),
                "i don't" to setOf("know", "think", "want", "have"),
                "i am" to setOf("not", "good", "on", "here")
            ),
            "uk" to mapOf(
                "як у" to setOf("тебе", "вас"),
                "у мене" to setOf("все", "є", "немає"),
                "я не" to setOf("знаю", "можу", "хочу")
            )
        )

}
