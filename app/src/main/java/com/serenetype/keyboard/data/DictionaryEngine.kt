package com.serenetype.keyboard.data

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import android.net.Uri
import android.os.UserManager
import com.serenetype.keyboard.gesture.GlideDecoder
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.gesture.WordCorpusProvider
import com.serenetype.keyboard.nlp.BinaryDict
import com.serenetype.keyboard.nlp.GrammarContextScorer
import com.serenetype.keyboard.nlp.MorphologyEngine
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.PhraseBeamDecoder
import com.serenetype.keyboard.nlp.PinyinEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

class DictionaryEngine private constructor(private val context: Context) {

    companion object {
        private val SUPPORTED_LANGS = listOf(
            "en", "ru", "uk", "es", "fr", "de", "pt", "it", "ar", "hi", "zh",
            "pl", "cs", "sk", "bg", "sr", "nl", "sv", "no", "da", "fi",
            "tr", "ro", "hu", "he", "fa", "id", "ms", "vi", "el"
        )
        private const val MAX_EXT_WORDS = 80_000
        private const val STAGING_PROMOTE_THRESHOLD = 3
        private val SPACE_ADJACENT_CHARS = setOf('v', 'b', 'n', 'm', 'c', 'с', 'м', 'и', 'т', 'ь', 'ю')

        private val ENGLISH_CONTRACTIONS: Map<String, String> = hashMapOf(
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

        private val ENGLISH_AMBIGUOUS_CONTRACTIONS: Map<String, String> = hashMapOf(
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

        private val ENGLISH_CONTRACTION_FORMS: Set<String> = HashSet<String>(96).apply {
            ENGLISH_CONTRACTIONS.values.forEach { add(it.lowercase()) }
            ENGLISH_AMBIGUOUS_CONTRACTIONS.values.forEach { add(it.lowercase()) }
        }

        private val RUSSIAN_HYPHENATED: Map<String, String> = hashMapOf(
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

        private val ONE_LETTER_WORDS: Map<String, Set<String>> = mapOf(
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

        private val LANGUAGE_DIACRITIC_FIXES: Map<String, Map<String, String>> = mapOf(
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

        private val EN_TO_RU_LAYOUT: Map<Char, Char> = hashMapOf(
            'q' to 'й', 'w' to 'ц', 'e' to 'у', 'r' to 'к', 't' to 'е', 'y' to 'н',
            'u' to 'г', 'i' to 'ш', 'o' to 'щ', 'p' to 'з', '[' to 'х', ']' to 'ъ',
            'a' to 'ф', 's' to 'ы', 'd' to 'в', 'f' to 'а', 'g' to 'п', 'h' to 'р',
            'j' to 'о', 'k' to 'л', 'l' to 'д', ';' to 'ж', '\'' to 'э',
            'z' to 'я', 'x' to 'ч', 'c' to 'с', 'v' to 'м', 'b' to 'и', 'n' to 'т',
            'm' to 'ь', ',' to 'б', '.' to 'ю'
        )
        private val RU_TO_EN_LAYOUT: Map<Char, Char> = HashMap<Char, Char>(40).apply {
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

        private fun isWordChar(c: Char): Boolean {
            if (c.isLetter()) return true
            val t = Character.getType(c)
            return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()
        }

        private fun isValidWordToken(w: String): Boolean {
            if (w.isEmpty()) return false
            for (i in w.indices) {
                val c = w[i]
                if (!isWordChar(c)) {
                    if ((c != '\'' && c != '’') || i == 0 || i == w.lastIndex) return false
                }
            }
            return true
        }

        private val SEEDED_BIGRAMS: Map<String, Map<String, Set<String>>> = mapOf(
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

        private val SEEDED_TRIGRAMS: Map<String, Map<String, Set<String>>> = mapOf(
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

        @Volatile
        private var instance: DictionaryEngine? = null

        fun getInstance(context: Context): DictionaryEngine {
            return instance ?: synchronized(this) {
                instance ?: DictionaryEngine(context.applicationContext).also { instance = it }
            }
        }
    }

    private val binaryDicts = ConcurrentHashMap<String, BinaryDict>()
    private val userWordsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()
    private val userWordsByFirstChar = ConcurrentHashMap<String, ConcurrentHashMap<Char, ConcurrentHashMap<String, Int>>>()
    private val stagingWordsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()
    private val wordBigramsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>()
    private val wordTrigramsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>()
    private val suppressedWords = ConcurrentHashMap.newKeySet<String>()
    private val noAutocorrectWords = ConcurrentHashMap.newKeySet<String>()
    private val rejectedCorrectionPairs = ConcurrentHashMap<String, MutableSet<String>>()
    private val recentSessionWords = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 128
        }
    )
    private val recentSessionBigrams = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 128
        }
    )
    private val blacklistedWords = ConcurrentHashMap.newKeySet<String>()
    private val disabledExtendedLangs = ConcurrentHashMap.newKeySet<String>()
    private val precalcBigrams = ConcurrentHashMap<String, MutableMap<String, List<String>>>()
    private val precalcTrigrams = ConcurrentHashMap<String, MutableMap<String, List<String>>>()

    private val deContext = context.createDeviceProtectedStorageContext()
    private val userDictFile = File(context.filesDir, "user_dict.json")
    private val userBigramsFile = File(context.filesDir, "user_bigrams.json")
    private val userTrigramsFile = File(context.filesDir, "user_trigrams.json")
    private val downloadedDir = File(deContext.filesDir, "dicts").apply { mkdirs() }

    private fun isUserUnlocked(): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked != false

    private val loadMutex = Mutex()
    private val glideDecoder = GlideDecoder()
    private val saveLock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var saveJob: Job? = null

    @Volatile
    private var loaded = false

    val isLoaded: Boolean
        get() = loaded
    @Volatile
    private var dirtyWords = false
    @Volatile
    private var dirtyBigrams = false
    @Volatile
    private var dirtyTrigrams = false

    suspend fun reloadUserData() = withContext(Dispatchers.IO) {
        saveJob?.cancel()
        dirtyWords = false
        dirtyBigrams = false
        dirtyTrigrams = false
        loadMutex.withLock {
            synchronized(saveLock) {
                userWordsByLang.clear()
                userWordsByFirstChar.clear()
                stagingWordsByLang.clear()
                wordBigramsByLang.clear()
                wordTrigramsByLang.clear()
                loadUserDict()
                loadUserBigrams()
                loadUserTrigrams()
            }
        }
    }

    suspend fun ensureLoaded(initialLangs: Collection<String> = listOf("en", "ru", "uk")) = withContext(Dispatchers.IO) {
        val targetLangs = initialLangs.filter { it in SUPPORTED_LANGS }.ifEmpty { listOf("en", "ru", "uk") }.distinct()
        loadMutex.withLock {
            if (!loaded) {
                if (isUserUnlocked()) {
                    loadUserDict()
                    loadUserBigrams()
                    loadUserTrigrams()
                }
                loadPrecalculatedNgrams()
                loaded = true
            }
            for (lang in targetLangs) {
                if (!binaryDicts.containsKey(lang)) {
                    ensureBinaryDict(lang, forceRebuild = false)
                }
            }
        }
    }

    fun ensureLanguageLoadedAsync(lang: String) {
        if (lang !in SUPPORTED_LANGS || binaryDicts.containsKey(lang)) return
        ioScope.launch {
            loadMutex.withLock {
                if (!binaryDicts.containsKey(lang)) {
                    ensureBinaryDict(lang, forceRebuild = false)
                }
            }
        }
    }

    private fun getOrLoadBinaryDict(lang: String): BinaryDict? {
        binaryDicts[lang]?.let { return it }
        if (lang !in SUPPORTED_LANGS) return null
        val sdictFile = File(downloadedDir, "${lang}_v6.sdict")
        if (sdictFile.exists()) {
            val opened = BinaryDict.open(sdictFile)
            if (opened != null) {
                opened.warmUp()
                binaryDicts[lang] = opened
                return opened
            }
        }
        ensureLanguageLoadedAsync(lang)
        return binaryDicts[lang]
    }

    private fun ensureBinaryDict(lang: String, forceRebuild: Boolean) {
        File(downloadedDir, "${lang}_v3.sdict").delete()
        File(downloadedDir, "${lang}_v4.sdict").delete()
        File(downloadedDir, "${lang}_v5.sdict").delete()
        val sdictFile = File(downloadedDir, "${lang}_v6.sdict")
        val extFile = File(downloadedDir, "${lang}_ext.txt")
        val needsBuild = forceRebuild ||
            !sdictFile.exists() ||
            (extFile.exists() && extFile.lastModified() > sdictFile.lastModified())

        if (needsBuild) {
            val map = HashMap<String, Int>(8192)
            runCatching {
                context.assets.open("dict/${lang}_base.txt").bufferedReader().useLines { lines ->
                    var wordIdx = 0
                    lines.forEach { line ->
                        var start = -1
                        for (i in 0..line.length) {
                            val isSpace = i == line.length || line[i].isWhitespace()
                            if (!isSpace && start == -1) {
                                start = i
                            } else if (isSpace && start != -1) {
                                val w = line.substring(start, i).lowercase()
                                start = -1
                                val minLen = if (lang == "zh") 1 else 2
                                if (w.length >= minLen && !map.containsKey(w)) {
                                    val rank = (22000.0 / (1.0 + kotlin.math.ln(1.0 + wordIdx * 0.08))).toInt().coerceAtLeast(25)
                                    map[w] = rank
                                    wordIdx++
                                }
                            }
                        }
                    }
                }
            }
            val hasBundledExt = BuildConfig.IS_OFFLINE_BUILD &&
                (runCatching { context.assets.list("dict")?.contains("${lang}_ext.txt") == true }.getOrDefault(false))
            if ((extFile.exists() || hasBundledExt) && lang !in disabledExtendedLangs) {
                runCatching {
                    val reader = if (extFile.exists()) {
                        extFile.bufferedReader()
                    } else {
                        context.assets.open("dict/${lang}_ext.txt").bufferedReader()
                    }
                    reader.useLines { lines ->
                        var count = 0
                        var fallbackFreq = 18000
                        for (line in lines) {
                            if (count >= MAX_EXT_WORDS) break
                            val trimmed = line.trim()
                            if (trimmed.isEmpty()) continue
                            val sepIdx = trimmed.indexOfFirst { it == '\t' || it == ' ' }
                            val w = (if (sepIdx > 0) trimmed.substring(0, sepIdx) else trimmed).lowercase()
                            val minLen = if (lang == "zh") 1 else 2
                            if (w.length < minLen || w.length > 28 || w.any { !isWordChar(it) }) continue
                            val rawFreq = if (sepIdx > 0) {
                                trimmed.substring(sepIdx + 1).trim().toLongOrNull() ?: 0L
                            } else 0L
                            val scaledFreq = if (rawFreq > 0L) {
                                ((rawFreq + 1).toDouble().pow(0.42) * 35.0).toInt().coerceIn(10, 65000)
                            } else {
                                fallbackFreq.coerceAtLeast(10).also { if (fallbackFreq > 10) fallbackFreq-- }
                            }
                            val prev = map[w]
                            if (prev == null || scaledFreq > prev) {
                                map[w] = scaledFreq
                            }
                            count++
                        }
                    }
                }
            }
            if (map.isNotEmpty()) {
                BinaryDict.buildFromWordFreqs(map, sdictFile)
            }
        }

        var opened = if (sdictFile.exists()) BinaryDict.open(sdictFile) else null
        if (opened == null && !needsBuild) {
            sdictFile.delete()
            ensureBinaryDict(lang, forceRebuild = true)
            return
        }
        if (opened != null) {
            opened.warmUp()
            binaryDicts[lang] = opened
        }
    }

    private fun loadUserDict() {
        if (!userDictFile.exists()) return
        runCatching {
            val obj = JSONObject(userDictFile.readText())
            obj.keys().forEach { k ->
                val v = obj.opt(k)
                if (v is JSONObject) {
                    val langMap = userWordsByLang.getOrPut(k) { ConcurrentHashMap() }
                    val fcMap = userWordsByFirstChar.getOrPut(k) { ConcurrentHashMap() }
                    v.keys().forEach { w ->
                        val cnt = v.optInt(w, 1)
                        if (cnt >= STAGING_PROMOTE_THRESHOLD && w.isNotEmpty()) {
                            langMap[w] = cnt
                            fcMap.getOrPut(w[0]) { ConcurrentHashMap() }[w] = cnt
                        }
                    }
                } else if (v is Number) {
                    val cnt = v.toInt()
                    if (cnt >= STAGING_PROMOTE_THRESHOLD) {
                        val lang = if (k.any { it in '\u0400'..'\u04FF' }) "ru" else "en"
                        if (k.isNotEmpty()) {
                            userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }[k] = cnt
                            userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
                                .getOrPut(k[0]) { ConcurrentHashMap() }[k] = cnt
                        }
                    }
                }
            }
        }
    }

    private fun loadUserBigrams() {
        loadNestedCounts(userBigramsFile, wordBigramsByLang)
    }

    private fun loadUserTrigrams() {
        loadNestedCounts(userTrigramsFile, wordTrigramsByLang)
    }

    private fun loadPrecalculatedNgrams() {
        runCatching {
            context.assets.open("dict/ngrams_base.txt").bufferedReader().useLines { lines ->
                lines.forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    val parts = line.split("|")
                    if (parts.size < 3) return@forEach
                    val lang = parts[0]
                    val ctx = parts[1]
                    val nextList = parts.subList(2, parts.size).filter { it.isNotEmpty() }
                    if (nextList.isEmpty()) return@forEach
                    if (' ' in ctx) {
                        precalcTrigrams.getOrPut(lang) { HashMap() }[ctx] = nextList
                    } else {
                        precalcBigrams.getOrPut(lang) { HashMap() }[ctx] = nextList
                    }
                }
            }
        }
    }

    private fun isBlocked(lowerWord: String): Boolean =
        lowerWord in suppressedWords || lowerWord in blacklistedWords

    fun syncBlacklist(words: Set<String>) {
        blacklistedWords.clear()
        words.forEach { raw ->
            val w = raw.trim().lowercase()
            if (w.isNotEmpty()) {
                blacklistedWords.add(w)
                userWordsByLang.values.forEach { it.remove(w) }
                userWordsByFirstChar.values.forEach { fc -> fc[w[0]]?.remove(w) }
                stagingWordsByLang.values.forEach { it.remove(w) }
            }
        }
    }

    private fun loadNestedCounts(
        file: File,
        target: ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>
    ) {
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            root.keys().forEach { lang ->
                val langObj = root.optJSONObject(lang) ?: return@forEach
                val langMap = target.getOrPut(lang) { ConcurrentHashMap() }
                langObj.keys().forEach { prev ->
                    val nextObj = langObj.optJSONObject(prev) ?: return@forEach
                    val nextMap = langMap.getOrPut(prev) { ConcurrentHashMap() }
                    nextObj.keys().forEach { nx -> nextMap[nx] = nextObj.optInt(nx, 1) }
                }
            }
        }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = ioScope.launch {
            delay(2500L)
            saveUserDataBlocking()
        }
    }

    fun flushUserDictAsync() {
        saveJob?.cancel()
        saveJob = ioScope.launch {
            saveUserDataBlocking()
        }
    }

    private fun saveUserDataBlocking() = synchronized(saveLock) {
        if (!isUserUnlocked()) return@synchronized
        if (dirtyWords) {
            dirtyWords = false
            runCatching {
                val root = JSONObject()
                userWordsByLang.forEach { (lang, words) ->
                    val langObj = JSONObject()
                    words.forEach { (k, v) -> langObj.put(k, v) }
                    root.put(lang, langObj)
                }
                val tmp = File(userDictFile.parentFile, "${userDictFile.name}.tmp")
                tmp.writeText(root.toString())
                if (!tmp.renameTo(userDictFile)) {
                    userDictFile.writeText(root.toString())
                    tmp.delete()
                }
            }
        }
        if (dirtyBigrams) {
            dirtyBigrams = false
            saveNestedCounts(userBigramsFile, wordBigramsByLang)
        }
        if (dirtyTrigrams) {
            dirtyTrigrams = false
            saveNestedCounts(userTrigramsFile, wordTrigramsByLang)
        }
    }

    private fun saveNestedCounts(
        file: File,
        src: ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>
    ) {
        runCatching {
            val bRoot = JSONObject()
            src.forEach { (lang, prevs) ->
                val langObj = JSONObject()
                prevs.forEach { (prev, nexts) ->
                    val nObj = JSONObject()
                    nexts.forEach { (nx, cnt) -> nObj.put(nx, cnt) }
                    langObj.put(prev, nObj)
                }
                bRoot.put(lang, langObj)
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(bRoot.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(bRoot.toString())
                tmp.delete()
            }
        }
    }

    fun learnWord(rawWord: String, lang: String = "en", prevWord1: String? = null, prevWord2: String? = null) {
        val trimmed = rawWord.trim()
        if (hasAccidentalMidUpper(trimmed)) return
        val w = trimmed.lowercase()
        if (w.length < 2 || w.length > 32 || !isValidWordToken(w)) return
        for (i in 0 until w.length - 2) {
            if (w[i] == w[i + 1] && w[i + 1] == w[i + 2]) return
        }
        if (isBlocked(w)) return

        val knownInBase = getOrLoadBinaryDict(lang)?.isKnown(w) == true
        if (!knownInBase) {
            val langMap = userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
            val fcMap = userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
            if (langMap.containsKey(w)) {
                val updated = langMap.merge(w, 1, Int::plus) ?: 1
                fcMap.getOrPut(w[0]) { ConcurrentHashMap() }[w] = updated
                dirtyWords = true
                scheduleSave()
            } else {
                // Quarantine staging buffer: promote only after STAGING_PROMOTE_THRESHOLD independent uses
                val staging = stagingWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
                if (staging.size > 4000) staging.clear()
                val hits = staging.merge(w, 1, Int::plus) ?: 1
                if (hits >= STAGING_PROMOTE_THRESHOLD) {
                    staging.remove(w)
                    langMap.putIfAbsent(w, STAGING_PROMOTE_THRESHOLD)
                    fcMap.getOrPut(w[0]) { ConcurrentHashMap() }.putIfAbsent(w, STAGING_PROMOTE_THRESHOLD)
                    if (langMap.size > 10_000) {
                        langMap.entries.sortedBy { it.value }.take(langMap.size - 9_500).forEach { (rmWord, _) ->
                            langMap.remove(rmWord)
                            if (rmWord.isNotEmpty()) fcMap[rmWord[0]]?.remove(rmWord)
                        }
                    }
                    dirtyWords = true
                    scheduleSave()
                }
            }
        }

        val nowMs = System.currentTimeMillis()
        recentSessionWords["$lang	$w"] = nowMs
        val wKnownForNgram = knownInBase || userWordsByLang[lang]?.containsKey(w) == true
        val p1 = prevWord1?.trim()?.lowercase()
        if (!p1.isNullOrEmpty() && p1.length >= 2) {
            recentSessionBigrams["$lang	$p1	$w"] = nowMs
        }
        if (wKnownForNgram && !p1.isNullOrEmpty() && p1.length >= 2) {
            val langBigrams = wordBigramsByLang.getOrPut(lang) { ConcurrentHashMap() }
            val nextMap = langBigrams.getOrPut(p1) { ConcurrentHashMap() }
            nextMap.merge(w, 1, Int::plus)
            if (nextMap.size > 24) {
                nextMap.minByOrNull { it.value }?.key?.let { nextMap.remove(it) }
            }
            dirtyBigrams = true
            if (langBigrams.size > 2000) {
                langBigrams.entries
                    .sortedBy { e -> e.value.values.sum() }
                    .take(langBigrams.size - 1800)
                    .forEach { langBigrams.remove(it.key) }
            }

            val p2 = prevWord2?.trim()?.lowercase()
            if (!p2.isNullOrEmpty() && p2.length >= 2) {
                val triKey = "$p2 $p1"
                val langTrigrams = wordTrigramsByLang.getOrPut(lang) { ConcurrentHashMap() }
                val triNext = langTrigrams.getOrPut(triKey) { ConcurrentHashMap() }
                triNext.merge(w, 1, Int::plus)
                if (triNext.size > 20) {
                    triNext.minByOrNull { it.value }?.key?.let { triNext.remove(it) }
                }
                dirtyTrigrams = true
                if (langTrigrams.size > 1500) {
                    langTrigrams.entries
                        .sortedBy { e -> e.value.values.sum() }
                        .take(langTrigrams.size - 1350)
                        .forEach { langTrigrams.remove(it.key) }
                }
            }
            scheduleSave()
        }
    }

    fun suppressCorrection(rawWord: String, lang: String = "en", rejectedReplacement: String? = null) {
        val w = rawWord.trim().lowercase()
        if (w.isEmpty()) return
        noAutocorrectWords.add(w)
        val rej = rejectedReplacement?.trim()?.lowercase()
        if (!rej.isNullOrEmpty() && rej != w) {
            rejectedCorrectionPairs.getOrPut(w) { ConcurrentHashMap.newKeySet() }.add(rej)
        }
        // Learn user's preference when they explicitly undo an autocorrect
        if (w.length >= 2 && isValidWordToken(w) && w !in blacklistedWords) {
            val staging = stagingWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
            val hits = staging.merge(w, 1, Int::plus) ?: 1
            if (hits >= STAGING_PROMOTE_THRESHOLD) {
                staging.remove(w)
                userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }.putIfAbsent(w, STAGING_PROMOTE_THRESHOLD)
                userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
                    .getOrPut(w[0]) { ConcurrentHashMap() }.putIfAbsent(w, STAGING_PROMOTE_THRESHOLD)
                dirtyWords = true
                scheduleSave()
            }
        }
    }

    fun rejectWord(rawWord: String, lang: String = "en") {
        val w = rawWord.trim().lowercase()
        if (w.isEmpty()) return
        suppressedWords.add(w)
        stagingWordsByLang[lang]?.remove(w)
        val userMap = userWordsByLang[lang]
        if (userMap != null) {
            val cur = userMap[w]
            if (cur != null && cur <= 5) {
                userMap.remove(w)
                if (w.isNotEmpty()) userWordsByFirstChar[lang]?.get(w[0])?.remove(w)
                dirtyWords = true
                scheduleSave()
            }
        }
    }

    fun getWordFreq(word: String, lang: String): Int {
        if (!loaded || word.isBlank()) return 0
        val lower = word.lowercase()
        val userFreq = userWordsByLang[lang]?.get(lower) ?: 0
        val dictFreq = getOrLoadBinaryDict(lang)?.getWordFrequency(lower) ?: 0
        return maxOf(userFreq, dictFreq)
    }

    fun isKnown(word: String, lang: String): Boolean {
        val lower = word.lowercase()
        if (lower in blacklistedWords) return false
        if (lang == "en" && lower in ENGLISH_CONTRACTION_FORMS) return true
        if (userWordsByLang[lang]?.containsKey(lower) == true) return true
        val dict = getOrLoadBinaryDict(lang) ?: return false
        if (dict.isKnown(lower)) return true
        return MorphologyEngine.isKnownInflection(lower, lang, dict)
    }

    fun getNextCharPriors(prefix: String, lang: String): Map<Char, Float> {
        if (!loaded || prefix.isEmpty()) return emptyMap()
        val lower = prefix.lowercase()
        val dictPriors = getOrLoadBinaryDict(lang)?.getNextCharPriors(lower)
        val bucket = userWordsByFirstChar[lang]?.get(lower[0])
        if (bucket == null || bucket.isEmpty()) {
            return dictPriors ?: emptyMap()
        }
        val merged = dictPriors?.toMutableMap() ?: HashMap()
        for ((w, cnt) in bucket) {
            if (w.length > lower.length && w.startsWith(lower)) {
                val nx = w[lower.length]
                val boost = (cnt * 0.08f).coerceAtMost(0.45f)
                merged[nx] = ((merged[nx] ?: 0f) + boost).coerceAtMost(1f)
            }
        }
        return merged
    }

    private fun contextBonus(cand: String, lang: String, p1: String?, p2: String?): Int {
        var bonus = GrammarContextScorer.score(cand, lang, p1, p2)
        if (!p1.isNullOrEmpty()) {
            if (SEEDED_BIGRAMS[lang]?.get(p1)?.contains(cand) == true ||
                precalcBigrams[lang]?.get(p1)?.contains(cand) == true
            ) {
                bonus += 2200
            }
            val bgHits = wordBigramsByLang[lang]?.get(p1)?.get(cand) ?: 0
            if (bgHits > 0) {
                bonus += (bgHits * 900).coerceAtMost(3600)
            }
            if (!p2.isNullOrEmpty()) {
                val triKey = "$p2 $p1"
                if (SEEDED_TRIGRAMS[lang]?.get(triKey)?.contains(cand) == true ||
                    precalcTrigrams[lang]?.get(triKey)?.contains(cand) == true
                ) {
                    bonus += 3000
                }
                val triHits = wordTrigramsByLang[lang]?.get(triKey)?.get(cand) ?: 0
                if (triHits > 0) {
                    bonus += (triHits * 1650).coerceAtMost(5200)
                }
            }
            val hist = if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)
            val neuralBigram = NeuralModelManager.loadedModel?.scoreBigram(p1, cand) ?: 0
            bonus += neuralBigram
            val bgRecentMs = recentSessionBigrams["$lang	$p1	$cand"]
            if (bgRecentMs != null) {
                val ageMin = ((System.currentTimeMillis() - bgRecentMs).coerceAtLeast(0L)) / 60_000L
                if (ageMin < 15L) bonus += (1150 - (ageMin * 60L).toInt()).coerceAtLeast(250)
            }
            val neuralAffinity = NeuralContextEngine.scoreLongContext(cand, hist, lang)
            bonus += (neuralAffinity * 650f).toInt()
        }
        val wRecentMs = recentSessionWords["$lang	$cand"]
        if (wRecentMs != null) {
            val ageMin = ((System.currentTimeMillis() - wRecentMs).coerceAtLeast(0L)) / 60_000L
            if (ageMin < 15L) bonus += (650 - (ageMin * 35L).toInt()).coerceAtLeast(120)
        }
        return bonus
    }

    internal fun trySplitMissedSpace(
        lower: String,
        lang: String,
        prevWord1: String? = null,
        prevWord2: String? = null,
        touchPoints: List<Pair<Float, Float>?> = emptyList(),
        keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
        avgKeyWidthPx: Float = 0f,
        allowTypoSplits: Boolean = true,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): Pair<String, Int>? {
        val len = lower.length
        if (len < 3) return null
        val dict = getOrLoadBinaryDict(lang) ?: return null
        val userMap = userWordsByLang[lang]
        val singleSet = ONE_LETTER_WORDS[lang]
        val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null }
        val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }

        fun partFreq(part: String): Int {
            if (part.length == 1) {
                return if (singleSet != null && part in singleSet) {
                    maxOf(dict.getWordFrequency(part), 3200)
                } else 0
            }
            return maxOf(dict.getWordFrequency(part), (userMap?.get(part) ?: 0) * 180)
        }

        fun formatPart(part: String): String =
            if (lang == "en" && part == "i") "I" else part

        var bestSplit: String? = null
        var bestScore = Int.MIN_VALUE

        // 1. 2-word direct split (supports 1-letter words at start OR end: "уменя", "iam", "ктоя")
        for (i in 1..(len - 1)) {
            val left = lower.substring(0, i)
            val right = lower.substring(i)
            if (left.length == 1 && right.length == 1) continue
            val lf = partFreq(left)
            val rf = partFreq(right)
            val pairCtx = contextBonus(right, lang, left, p1)
            val hasStrongPair = pairCtx >= 1200
            val minL = if (left.length == 1) (if (hasStrongPair) 500 else 1200) else (if (hasStrongPair) 200 else 420)
            val minR = if (right.length == 1) (if (hasStrongPair) 500 else 1200) else (if (hasStrongPair) 200 else 420)
            if (lf >= minL && rf >= minR) {
                val avgLog = (ln(lf + 1.0) + ln(rf + 1.0)) * 0.5
                val ctx = (contextBonus(left, lang, p1, p2) + (pairCtx / 2)).coerceAtMost(2800)
                val singlePenalty = if (left.length == 1 || right.length == 1) 700 else 0
                val splitPenalty = if (hasStrongPair) 250 else 950
                val score = (avgLog * 640.0).toInt() - splitPenalty + ctx - singlePenalty
                if (score > bestScore) {
                    bestScore = score
                    bestSplit = "${formatPart(left)} ${formatPart(right)}"
                }
            }
        }

        // 2. 3-word direct split ("кактытут" -> "как ты тут", "iloveyou" -> "I love you")
        if (len in 5..18) {
            for (i in 1..(len - 3)) {
                val w1 = lower.substring(0, i)
                val f1 = partFreq(w1)
                if (f1 < 220) continue
                for (j in (i + 1)..(len - 1)) {
                    val w2 = lower.substring(i, j)
                    val w3 = lower.substring(j)
                    if (w1.length == 1 && w2.length == 1 && w3.length == 1) continue
                    val f2 = partFreq(w2)
                    if (f2 < 220) continue
                    val f3 = partFreq(w3)
                    if (f3 < 220) continue
                    val avgLog = (ln(f1 + 1.0) + ln(f2 + 1.0) + ln(f3 + 1.0)) / 3.0
                    val ctx = (
                        contextBonus(w1, lang, p1, p2) +
                            (contextBonus(w2, lang, w1, p1) / 2) +
                            (contextBonus(w3, lang, w2, w1) / 2)
                        ).coerceAtMost(3600)
                    val score = (avgLog * 620.0).toInt() - 1600 + ctx
                    if (score > bestScore) {
                        bestScore = score
                        bestSplit = "${formatPart(w1)} ${formatPart(w2)} ${formatPart(w3)}"
                    }
                }
            }
        }

        // 3. Accidental bottom-row char instead of space: "goodbmorning" -> "good morning"
        if (len >= 5) {
            for (i in 2..(len - 2)) {
                if (lower[i] !in SPACE_ADJACENT_CHARS) continue
                val left = lower.substring(0, i)
                val right = lower.substring(i + 1)
                if (left.length < 2 || right.length < 2) continue
                val lf = partFreq(left)
                val rf = partFreq(right)
                if (lf >= 250 && rf >= 250) {
                    val avgLog = (ln(lf + 1.0) + ln(rf + 1.0)) * 0.5
                    val ctx = (contextBonus(left, lang, p1, p2) + (contextBonus(right, lang, left, p1) / 2)).coerceAtMost(3000)
                    val score = (avgLog * 660.0).toInt() + 150 + ctx
                    if (score > bestScore) {
                        bestScore = score
                        bestSplit = "${formatPart(left)} ${formatPart(right)}"
                    }
                }
            }
        }

        // 4A. Typo inside one half of a 2-word split (supports 1-letter words & spatial touch points):
        // e.g. "hellowrold" -> "hello world", "нужночтоьы" -> "нужно чтобы", "ямодет" -> "я может"
        val hasFullTouches = touchPoints.size >= len
        if (allowTypoSplits && bestSplit == null && len in 4..18) {
            for (i in 1..(len - 1)) {
                val left = lower.substring(0, i)
                val right = lower.substring(i)
                if (left.length == 1 && right.length == 1) continue
                val lf = partFreq(left)
                val rf = partFreq(right)
                val minExact = 650
                if (lf >= minExact && right.length >= 3) {
                    val rightTouches = if (hasFullTouches) touchPoints.subList(i, len) else emptyList()
                    val fixedRight = dict.findTopCandidates(
                        lowerWord = right,
                        touchPoints = rightTouches,
                        keyCenters = keyCenters,
                        avgKeyWidthPx = avgKeyWidthPx,
                        maxResults = 1,
                        maxEditsOverride = if (right.length >= 5) 2 else 1,
                        maxVisitsOverride = 650,
                        keyBiasX = keyBiasX,
                        keyBiasY = keyBiasY,
                    ).firstOrNull()?.first
                    if (fixedRight != null) {
                        val cf = dict.getWordFrequency(fixedRight)
                        if (cf >= 650) {
                            val avgLog = (ln(lf + 1.0) + ln(cf + 1.0)) * 0.5
                            val ctx = (contextBonus(left, lang, p1, p2) + (contextBonus(fixedRight, lang, left, p1) / 2)).coerceAtMost(2400)
                            val singlePenalty = if (left.length == 1) 200 else 0
                            val score = (avgLog * 600.0).toInt() - 1800 - singlePenalty + ctx
                            if (score > bestScore) {
                                bestScore = score
                                bestSplit = "${formatPart(left)} ${formatPart(fixedRight)}"
                            }
                        }
                    }
                }
                if (rf >= minExact && left.length >= 3) {
                    val leftTouches = if (hasFullTouches) touchPoints.subList(0, i) else emptyList()
                    val fixedLeft = dict.findTopCandidates(
                        lowerWord = left,
                        touchPoints = leftTouches,
                        keyCenters = keyCenters,
                        avgKeyWidthPx = avgKeyWidthPx,
                        maxResults = 1,
                        maxEditsOverride = if (left.length >= 5) 2 else 1,
                        maxVisitsOverride = 650,
                        keyBiasX = keyBiasX,
                        keyBiasY = keyBiasY,
                    ).firstOrNull()?.first
                    if (fixedLeft != null) {
                        val cf = dict.getWordFrequency(fixedLeft)
                        if (cf >= 650) {
                            val avgLog = (ln(cf + 1.0) + ln(rf + 1.0)) * 0.5
                            val ctx = (contextBonus(fixedLeft, lang, p1, p2) + (contextBonus(right, lang, fixedLeft, p1) / 2)).coerceAtMost(2400)
                            val singlePenalty = if (right.length == 1) 200 else 0
                            val score = (avgLog * 600.0).toInt() - 1800 - singlePenalty + ctx
                            if (score > bestScore) {
                                bestScore = score
                                bestSplit = "${formatPart(fixedLeft)} ${formatPart(right)}"
                            }
                        }
                    }
                }
            }
        }

        // 4B. 1-edit typo in BOTH halves of a concatenated pair: "модетчтоьы" -> "может чтобы"
        if (allowTypoSplits && bestSplit == null && len in 6..16) {
            for (i in 3..(len - 3)) {
                val left = lower.substring(0, i)
                val right = lower.substring(i)
                val leftTouches = if (hasFullTouches) touchPoints.subList(0, i) else emptyList()
                val rightTouches = if (hasFullTouches) touchPoints.subList(i, len) else emptyList()
                val fixedLeft = dict.findTopCandidates(
                    lowerWord = left,
                    touchPoints = leftTouches,
                    keyCenters = keyCenters,
                    avgKeyWidthPx = avgKeyWidthPx,
                    maxResults = 1,
                    maxEditsOverride = 1,
                    maxVisitsOverride = 300
                ).firstOrNull()?.first ?: continue
                val cfL = dict.getWordFrequency(fixedLeft)
                if (cfL < 500) continue
                val fixedRight = dict.findTopCandidates(
                    lowerWord = right,
                    touchPoints = rightTouches,
                    keyCenters = keyCenters,
                    avgKeyWidthPx = avgKeyWidthPx,
                    maxResults = 1,
                    maxEditsOverride = 1,
                    maxVisitsOverride = 300
                ).firstOrNull()?.first ?: continue
                val cfR = dict.getWordFrequency(fixedRight)
                if (cfR < 500) continue
                val avgLog = (ln(cfL + 1.0) + ln(cfR + 1.0)) * 0.5
                val ctx = (contextBonus(fixedLeft, lang, p1, p2) + (contextBonus(fixedRight, lang, fixedLeft, p1) / 2)).coerceAtMost(2200)
                val score = (avgLog * 580.0).toInt() - 2400 + ctx
                if (score > bestScore) {
                    bestScore = score
                    bestSplit = "${formatPart(fixedLeft)} ${formatPart(fixedRight)}"
                }
            }
        }

        val finalSplit = bestSplit ?: return null
        return finalSplit to bestScore
    }



    fun checkRetroactiveCorrection(
        prevWord: String,
        currentWord: String,
        earlierWord: String?,
        lang: String
    ): String? {
        if (!loaded) return null
        val dict = getOrLoadBinaryDict(lang)
        return NeuralContextEngine.checkRetroactiveCorrection(
            prevWord = prevWord,
            currentWord = currentWord,
            earlierWord = earlierWord,
            lang = lang
        ) { w1, w2 ->
            val userBi = wordBigramsByLang[lang]?.get(w1)?.get(w2) ?: 0
            val hasSeeded = SEEDED_BIGRAMS[lang]?.get(w1)?.contains(w2) == true ||
                precalcBigrams[lang]?.get(w1)?.contains(w2) == true
            val neuralBi = NeuralModelManager.loadedModel?.scoreBigram(w1, w2) ?: 0
            userBi * 120 + (if (hasSeeded) 250 else 0) + (neuralBi / 5)
        }
    }

    fun buildGlideCorpus(lang: String): WordCorpusProvider {
        val dict = getOrLoadBinaryDict(lang)
        val userMap = userWordsByLang[lang]
        return object : WordCorpusProvider {
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> =
                wordsForStartEnd(startChars, endChars, allowedChars = null)

            override fun wordsForStartEnd(
                startChars: Set<Char>,
                endChars: Set<Char>,
                allowedChars: Set<Char>?
            ): Sequence<Pair<String, Int>> {
                val out = LinkedHashMap<String, Int>(256)
                dict?.collectWordsByStartEnd(
                    startChars = startChars,
                    endChars = endChars,
                    maxResults = 1800,
                    allowedChars = allowedChars
                )?.forEach { (w, f) ->
                    if (!isBlocked(w)) out[w] = f
                }
                if (lang == "en") {
                    ENGLISH_CONTRACTIONS.forEach { (plain, contracted) ->
                        if (plain.length >= 2 && plain.first() in startChars && plain.last() in endChars && !isBlocked(contracted)) {
                            val prev = out[contracted] ?: 0
                            if (14_000 > prev) out[contracted] = 14_000
                        }
                    }
                } else if (lang == "ru") {
                    RUSSIAN_HYPHENATED.forEach { (plain, hyphenated) ->
                        if (plain.length >= 2 && plain.first() in startChars && plain.last() in endChars && !isBlocked(hyphenated)) {
                            val prev = out[hyphenated] ?: 0
                            if (12_000 > prev) out[hyphenated] = 12_000
                        }
                    }
                }
                userMap?.forEach { (w, cnt) ->
                    if (w.length >= 2 && w.first() in startChars && w.last() in endChars && !isBlocked(w)) {
                        val boosted = (cnt * 600).coerceIn(200, 65000)
                        val prev = out[w] ?: 0
                        if (boosted > prev) out[w] = boosted
                    }
                }
                return out.asSequence().map { it.key to it.value }
            }
        }
    }

    fun decodeGlide(
        rawPoints: List<GlidePoint>,
        keyGeometries: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        lang: String,
        prevWord1: String? = null,
        prevWord2: String? = null,
        secondaryLanguages: Collection<String> = emptyList(),
        limit: Int = 5,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): List<String> {
        if (!loaded || rawPoints.size < 2 || keyGeometries.isEmpty() || avgKeyWidthPx <= 1f) return emptyList()
        val effectiveKeys = if (keyBiasX != null || keyBiasY != null) {
            HashMap<Char, KeyGeometry>(keyGeometries.size).apply {
                for ((ch, g) in keyGeometries) {
                    val bx = (keyBiasX?.invoke(ch) ?: 0f) * 0.65f
                    val by = (keyBiasY?.invoke(ch) ?: 0f) * 0.65f
                    put(ch, if (bx != 0f || by != 0f) g.copy(cx = g.cx + bx, cy = g.cy + by) else g)
                }
            }
        } else keyGeometries
        val corpus = buildGlideCorpus(lang)
        var rawCands = glideDecoder.decode(
            rawPoints = rawPoints,
            keys = effectiveKeys,
            corpus = corpus,
            avgKeyWidthPx = avgKeyWidthPx,
            limit = (limit * 3).coerceAtLeast(16)
        )
        val primTopCost = rawCands.firstOrNull()?.spatialCost ?: Float.POSITIVE_INFINITY
        if (secondaryLanguages.isNotEmpty() && (rawCands.isEmpty() || primTopCost > 1.85f)) {
            for (secLang in secondaryLanguages) {
                val sl = secLang.lowercase()
                if (sl == lang || sl == "zh") continue
                val secCands = glideDecoder.decode(
                    rawPoints = rawPoints,
                    keys = effectiveKeys,
                    corpus = buildGlideCorpus(sl),
                    avgKeyWidthPx = avgKeyWidthPx,
                    limit = limit
                )
                val secTop = secCands.firstOrNull() ?: continue
                if (rawCands.isEmpty() || secTop.spatialCost + 0.35f < primTopCost) {
                    rawCands = (secCands + rawCands).sortedByDescending { it.score }
                    break
                }
            }
        }
        if (rawCands.isEmpty()) return emptyList()
        val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null }
        val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }
        val mappedList = rawCands
            .map { cand ->
                val mappedWord = when (lang) {
                    "en" -> ENGLISH_CONTRACTIONS[cand.word.lowercase()] ?: cand.word
                    "ru" -> RUSSIAN_HYPHENATED[cand.word.lowercase()] ?: cand.word
                    else -> cand.word
                }
                cand to mappedWord
            }
            .filter { (_, w) -> !isBlocked(w) }
        if (p1 != null && NeuralOnnxEngine.isT9ProLoaded && mappedList.isNotEmpty()) {
            val hist = if (p2 != null) listOf(p2, p1) else listOf(p1)
            NeuralOnnxEngine.scoreT9ContextBatch(hist, mappedList.map { it.second })
        }
        val ranked = mappedList
            .sortedByDescending { (cand, w) ->
                val rawNeuralCtx = if (p1 != null) {
                    val hist = if (p2 != null) listOf(p2, p1) else listOf(p1)
                    NeuralContextEngine.scoreLongContext(w, hist, lang)
                } else 0f
                val neuralCtx = (kotlin.math.tanh((rawNeuralCtx * 0.45f).toDouble()).toFloat()) * 0.45f
                cand.score + contextBonus(w, lang, p1, p2) * 0.00075f + neuralCtx
            }
            .map { (_, w) -> w }
            .distinct()
            .toMutableList()

        if (lang == "en" && ranked.isNotEmpty()) {
            val extra = ENGLISH_AMBIGUOUS_CONTRACTIONS[ranked.first().lowercase()]
            if (extra != null && !isBlocked(extra) && extra !in ranked) {
                ranked.add(1.coerceAtMost(ranked.size), extra)
            }
        }
        return ranked.take(limit)
    }

    fun decodeGlideBeam(
        rawPoints: List<GlidePoint>,
        keyGeometries: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        lang: String,
        prevWord1: String? = null,
        prevWord2: String? = null,
        secondaryLanguages: Collection<String> = emptyList(),
        limit: Int = 5,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): Pair<List<String>, List<Pair<String, Int>>> {
        val ranked = decodeGlide(
            rawPoints = rawPoints,
            keyGeometries = keyGeometries,
            avgKeyWidthPx = avgKeyWidthPx,
            lang = lang,
            prevWord1 = prevWord1,
            prevWord2 = prevWord2,
            secondaryLanguages = secondaryLanguages,
            limit = limit,
            keyBiasX = keyBiasX,
            keyBiasY = keyBiasY,
        )
        val beam = ranked.mapIndexed { idx, w ->
            val clean = w.lowercase()
            val freq = getOrLoadBinaryDict(lang)?.getWordFrequency(clean) ?: 100
            val base = (ln((freq + 1).toDouble()) * 420.0).toInt() + clean.length * 900 - idx * 950
            clean to base
        }
        return ranked to beam
    }

    fun suggestPinyin(rawPinyin: String, maxResults: Int = 8): List<String> =
        PinyinEngine.suggest(context, rawPinyin, maxResults)

    fun suggestStarterWords(lang: String, maxResults: Int = 3): List<String> {
        val out = LinkedHashSet<String>(maxResults * 2)
        val userTop = userWordsByLang[lang]
            ?.entries
            ?.asSequence()
            ?.filter { (w, _) -> w.length >= 2 && !isBlocked(w) }
            ?.sortedByDescending { it.value }
            ?.take(maxResults)
            ?.map { it.key }
            ?.toList()
            .orEmpty()
        out.addAll(userTop)
        val defaults = when (lang) {
            "ru" -> listOf("Привет", "Как", "Да")
            "uk" -> listOf("Привіт", "Як", "Так")
            "es" -> listOf("Hola", "Sí", "Gracias")
            "fr" -> listOf("Bonjour", "Oui", "Merci")
            "de" -> listOf("Hallo", "Ja", "Danke")
            "pt" -> listOf("Olá", "Tudo", "Obrigado")
            "it" -> listOf("Ciao", "Sì", "Grazie")
            "ar" -> listOf("مرحبا", "كيف", "شكرا")
            "hi" -> listOf("नमस्ते", "मैं", "हाँ")
            "zh" -> listOf("你好", "我", "谢谢")
            else -> listOf("I", "The", "Hi")
        }
        for (d in defaults) {
            if (out.size >= maxResults) break
            out.add(d)
        }
        return out.take(maxResults).toList()
    }

    fun suggestNextWords(
        lang: String,
        prevWord1: String?,
        prevWord2: String? = null,
        maxResults: Int = 3
    ): List<String> {
        if (!loaded) return emptyList()
        val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null } ?: return emptyList()
        val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }
        val scored = LinkedHashMap<String, Int>(16)

        if (!p2.isNullOrEmpty()) {
            val triKey = "$p2 $p1"
            precalcTrigrams[lang]?.get(triKey)?.forEachIndexed { idx, nx ->
                if (!isBlocked(nx)) {
                    scored[nx] = (scored[nx] ?: 0) + (2400 - idx * 60)
                }
            }
            SEEDED_TRIGRAMS[lang]?.get(triKey)?.forEachIndexed { idx, nx ->
                if (!isBlocked(nx)) {
                    val base = 2400 - idx * 60
                    val prev = scored[nx] ?: 0
                    if (base > prev) scored[nx] = base
                }
            }
            wordTrigramsByLang[lang]?.get(triKey)?.forEach { (nx, cnt) ->
                if (!isBlocked(nx)) {
                    scored[nx] = (scored[nx] ?: 0) + cnt * 2200
                }
            }
        }
        wordBigramsByLang[lang]?.get(p1)?.forEach { (nx, cnt) ->
            if (!isBlocked(nx)) {
                scored[nx] = (scored[nx] ?: 0) + cnt * 1100
            }
        }
        precalcBigrams[lang]?.get(p1)?.forEachIndexed { idx, nx ->
            if (!isBlocked(nx)) {
                val base = 950 - idx * 35
                val prev = scored[nx] ?: 0
                if (base > prev) scored[nx] = base
            }
        }
        SEEDED_BIGRAMS[lang]?.get(p1)?.forEachIndexed { idx, nx ->
            if (!isBlocked(nx)) {
                val base = 900 - idx * 40
                val prev = scored[nx] ?: 0
                if (base > prev) scored[nx] = base
            }
        }
        if (scored.isEmpty()) return emptyList()
        val hist = if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)
        return scored.entries
            .map { (cand, baseScore) ->
                val gram = GrammarContextScorer.score(cand, lang, p1, p2)
                val neural = (NeuralContextEngine.scoreLongContext(cand, hist, lang) * 450f).toInt()
                cand to (baseScore + gram + neural)
            }
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }
    }

    fun suggestCandidates(
        word: String,
        lang: String,
        prevWord1: String? = null,
        prevWord2: String? = null,
        touchPoints: List<Pair<Float, Float>?> = emptyList(),
        keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
        avgKeyWidthPx: Float = 0f,
        maxResults: Int = 3,
        secondaryLang: String? = null,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): List<String> {
        if (!loaded || word.isEmpty() || word.length > 18) return emptyList()
        if (!isValidWordToken(word)) return emptyList()
        val lower = word.lowercase()
        val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null }
        val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }

        if (lower.length == 1) {
            val scored1 = LinkedHashMap<String, Int>(12)
            if (lang == "en" && lower == "i") {
                scored1["I"] = 35000
            }
            userWordsByFirstChar[lang]?.get(lower[0])?.forEach { (cand, count) ->
                if (!isBlocked(cand) && cand.startsWith(lower)) {
                    scored1[cand] = 10000 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
                }
            }
            getOrLoadBinaryDict(lang)?.findPrefixCompletions(lower, maxResults = maxResults * 2)?.forEach { (cand, baseScore) ->
                if (!isBlocked(cand)) {
                    val sc = baseScore + contextBonus(cand, lang, p1, p2)
                    val prev = scored1[cand]
                    if (prev == null || sc > prev) scored1[cand] = sc
                }
            }
            return scored1.entries
                .sortedByDescending { it.value }
                .take(maxResults)
                .map { preserveCase(word, it.key) }
        }

        val scored = LinkedHashMap<String, Int>()
        if (lang == "ru") {
            RUSSIAN_HYPHENATED[lower]?.let { scored[it] = 25000 }
        }
        LANGUAGE_DIACRITIC_FIXES[lang]?.get(lower)?.let { fixed ->
            scored[fixed] = 25500
        }
        if (lang == "en") {
            val directContraction = ENGLISH_CONTRACTIONS[lower]
            if (directContraction != null) {
                scored[directContraction.lowercase()] = 26000
            } else {
                ENGLISH_AMBIGUOUS_CONTRACTIONS[lower]?.let { amb ->
                    scored[amb.lowercase()] = 18500
                }
            }
        }
        val exactKnown = isKnown(lower, lang)
        if (exactKnown) {
            scored[lower] = 22000 + contextBonus(lower, lang, p1, p2)
        }
        val firstCharBucket = userWordsByFirstChar[lang]?.get(lower[0])
        if (firstCharBucket != null && firstCharBucket.isNotEmpty()) {
            val wLen = lower.length
            for ((cand, count) in firstCharBucket) {
                if (!isBlocked(cand) && cand.length >= wLen && cand.startsWith(lower)) {
                    val sc = 9500 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
                    val prev = scored[cand]
                    if (prev == null || sc > prev) scored[cand] = sc
                }
            }
        }
        val langUserWords = userWordsByLang[lang]
        if (langUserWords != null && langUserWords.isNotEmpty() && lower.length >= 3) {
            val wLen = lower.length
            val lowerTail = lower.substring(1)
            for ((cand, count) in langUserWords) {
                if (isBlocked(cand)) continue
                val cLen = cand.length
                if (abs(cLen - wLen) > 1) continue
                if (cand.startsWith(lower)) continue
                if ((cand[0] == lower[0] || (cLen > 1 && cand[1] == lower[0]) || cand[0] == lower[1] || cand.endsWith(lowerTail)) &&
                    isEditDistanceOne(lower, cand)
                ) {
                    val sc = 5500 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
                    val prev = scored[cand]
                    if (prev == null || sc > prev) scored[cand] = sc
                }
            }
        }
        val rejectedForLower = rejectedCorrectionPairs[lower]
        val topCands = getOrLoadBinaryDict(lang)?.findTopCandidates(
            lowerWord = lower,
            touchPoints = touchPoints,
            keyCenters = keyCenters,
            avgKeyWidthPx = avgKeyWidthPx,
            maxResults = 12,
            maxEditsOverride = if (lower.length >= 5) null else 1,
            maxVisitsOverride = 1400,
            keyBiasX = keyBiasX,
            keyBiasY = keyBiasY,
        ).orEmpty()
        if (!p1.isNullOrEmpty() && NeuralOnnxEngine.isT9ProLoaded && topCands.isNotEmpty()) {
            val histPre = if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)
            NeuralOnnxEngine.scoreT9ContextBatch(histPre, topCands.map { it.first })
        }
        for ((cand, baseScore) in topCands) {
            if (isBlocked(cand)) continue
            if (rejectedForLower != null && cand in rejectedForLower) continue
            val sc = baseScore + contextBonus(cand, lang, p1, p2)
            val prev = scored[cand]
            if (prev == null || sc > prev) scored[cand] = sc
        }
        val prefixCands = getOrLoadBinaryDict(lang)?.findPrefixCompletions(lower, maxResults = 12).orEmpty()
        for ((cand, baseScore) in prefixCands) {
            if (isBlocked(cand)) continue
            val sc = baseScore + contextBonus(cand, lang, p1, p2)
            val prev = scored[cand]
            if (prev == null || sc > prev) scored[cand] = sc
        }
        if (!exactKnown) {
            getOrLoadBinaryDict(lang)?.let { dict ->
                val infList = MorphologyEngine.suggestInflectedCorrections(lower, lang, dict, ::isBlocked, maxResults = 6)
                for ((inf, infBaseScore) in infList) {
                    if (rejectedForLower != null && inf in rejectedForLower) continue
                    val sc = infBaseScore + contextBonus(inf, lang, p1, p2)
                    val prev = scored[inf]
                    if (prev == null || sc > prev) scored[inf] = sc
                }
            }
        }
        if (lower.length >= 3 && !exactKnown) {
            val allowTypo = scored.values.none { it >= 5200 }
            trySplitMissedSpace(lower, lang, p1, p2, touchPoints, keyCenters, avgKeyWidthPx, allowTypoSplits = allowTypo, keyBiasX = keyBiasX, keyBiasY = keyBiasY)?.let { (split, splitScore) ->
                val boosted = splitScore + 1200
                val prev = scored[split]
                if (prev == null || boosted > prev) scored[split] = boosted
            }
        }
        if (lower.length >= 3 && !exactKnown && secondaryLang != null) {
            translitWrongLayout(lower, lang)?.let { (mapped, targetLang) ->
                if (targetLang == secondaryLang && !isBlocked(mapped) && isKnown(mapped, targetLang)) {
                    scored[mapped] = 23500
                }
            }
        }
        val primary = scored.entries
            .sortedByDescending { it.value }
            .take(maxResults)
            .map { preserveCase(word, it.key) }
        if (secondaryLang != null && secondaryLang != lang && secondaryLang in SUPPORTED_LANGS) {
            val sec = suggestCandidates(
                word = word,
                lang = secondaryLang,
                prevWord1 = prevWord1,
                prevWord2 = prevWord2,
                touchPoints = touchPoints,
                keyCenters = keyCenters,
                avgKeyWidthPx = avgKeyWidthPx,
                maxResults = 1,
                secondaryLang = null
            )
            if (sec.isNotEmpty() && sec.first() !in primary) {
                return (primary.take(maxResults - 1) + sec.first()).distinct().take(maxResults)
            }
        }
        return primary
    }

    internal fun hasAccidentalMidUpper(word: String): Boolean {
        if (word.length < 2) return false
        if (word.all { !it.isLetter() || it.isUpperCase() }) return false
        for (i in 1 until word.length) {
            if (word[i].isUpperCase()) return true
        }
        return false
    }

    fun getScoredBeamCandidates(
        word: String,
        lang: String,
        touchPoints: List<Pair<Float, Float>?> = emptyList(),
        keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
        avgKeyWidthPx: Float = 0f,
        maxResults: Int = 4,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): List<Pair<String, Int>> {
        if (!loaded || word.length < 2 || word.length > 18) return emptyList()
        val lower = word.lowercase()
        val dict = getOrLoadBinaryDict(lang) ?: return emptyList()
        val raw = dict.findTopCandidates(
            lowerWord = lower,
            touchPoints = touchPoints,
            keyCenters = keyCenters,
            avgKeyWidthPx = avgKeyWidthPx,
            maxResults = maxResults,
            maxEditsOverride = 1,
            maxVisitsOverride = 1200,
            keyBiasX = keyBiasX,
            keyBiasY = keyBiasY,
        )
        return raw.filter { !isBlocked(it.first) }
    }

    fun decodeJointPhrase(
        prevWordCommitted: String,
        prevCandidates: List<Pair<String, Int>>,
        currWordTyped: String,
        currCandidates: List<Pair<String, Int>>,
        earlierWord: String?,
        lang: String,
        autocorrectMode: AutocorrectMode = AutocorrectMode.BALANCED,
    ): PhraseBeamDecoder.JointDecodeResult? {
        if (!loaded) return null
        val minGain = when (autocorrectMode) {
            AutocorrectMode.LIGHT -> 1850
            AutocorrectMode.BALANCED -> 1150
            AutocorrectMode.AGGRESSIVE -> 750
        }
        return PhraseBeamDecoder.decodeJoint(
            prevWordCommitted = prevWordCommitted,
            prevCandidates = prevCandidates,
            currWordTyped = currWordTyped,
            currCandidates = currCandidates,
            earlierWord = earlierWord,
            lang = lang,
            bigramScore = { w1, w2 ->
                val userBi = (wordBigramsByLang[lang]?.get(w1)?.get(w2) ?: 0) * 900
                val seeded = if (SEEDED_BIGRAMS[lang]?.get(w1)?.contains(w2) == true ||
                    precalcBigrams[lang]?.get(w1)?.contains(w2) == true
                ) 2200 else 0
                val neuralBi = NeuralModelManager.loadedModel?.scoreBigram(w1, w2) ?: 0
                userBi.coerceAtMost(3600) + seeded + neuralBi
            },
            trigramScore = { w0, w1, w2 ->
                val triKey = "$w0 $w1"
                val userTri = (wordTrigramsByLang[lang]?.get(triKey)?.get(w2) ?: 0) * 1650
                val seededTri = if (SEEDED_TRIGRAMS[lang]?.get(triKey)?.contains(w2) == true ||
                    precalcTrigrams[lang]?.get(triKey)?.contains(w2) == true
                ) 3000 else 0
                userTri.coerceAtMost(5200) + seededTri
            },
            minJointGain = minGain,
        )
    }

    private fun isPhoneticOrHomophone1Edit(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diffIdx = -1
        for (i in a.indices) {
            if (a[i] != b[i]) {
                if (diffIdx >= 0) return false
                diffIdx = i
            }
        }
        if (diffIdx < 0) return false
        val c1 = a[diffIdx]
        val c2 = b[diffIdx]
        return (c1 == 'з' && c2 == 'с') || (c1 == 'с' && c2 == 'з') ||
            (c1 == 'у' && c2 == 'ю') || (c1 == 'ю' && c2 == 'у') ||
            (c1 == 'а' && c2 == 'я') || (c1 == 'я' && c2 == 'а') ||
            (c1 == 'о' && c2 == 'а') || (c1 == 'а' && c2 == 'о') ||
            (c1 == 'е' && c2 == 'и') || (c1 == 'и' && c2 == 'е') ||
            (c1 == 'е' && c2 == 'ё') || (c1 == 'ё' && c2 == 'е') ||
            (c1 == 'д' && c2 == 'т') || (c1 == 'т' && c2 == 'д') ||
            (c1 == 'б' && c2 == 'п') || (c1 == 'п' && c2 == 'б') ||
            (c1 == 'в' && c2 == 'ф') || (c1 == 'ф' && c2 == 'в') ||
            (c1 == 'г' && c2 == 'к') || (c1 == 'к' && c2 == 'г') ||
            (c1 == 'ж' && c2 == 'ш') || (c1 == 'ш' && c2 == 'ж') ||
            (c1 == 'o' && c2 == 'a') || (c1 == 'a' && c2 == 'o') ||
            (c1 == 'e' && c2 == 'i') || (c1 == 'i' && c2 == 'e') ||
            (c1 == 'c' && c2 == 's') || (c1 == 's' && c2 == 'c')
    }

    fun suggestCorrection(
        word: String,
        lang: String,
        prevWord1: String? = null,
        prevWord2: String? = null,
        touchPoints: List<Pair<Float, Float>?> = emptyList(),
        keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
        avgKeyWidthPx: Float = 0f,
        autocorrectMode: AutocorrectMode = AutocorrectMode.BALANCED,
        wrongLayoutTargetLang: String? = null,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): String? {
        if (!loaded) return null
        if (lang == "en" && word == "i") return "I"
        val len = word.length
        if (len < 2 || len > 18) return null
        if (!isValidWordToken(word)) return null
        if (word.all { it.isUpperCase() } && len > 1 && (len <= 3 || isKnown(word.lowercase(), lang))) return null

        val midUpper = hasAccidentalMidUpper(word)
        val lower = word.lowercase()
        if (lower in noAutocorrectWords || isBlocked(lower)) return null
        val rejectedForLower = rejectedCorrectionPairs[lower]
        if (lang == "en") {
            ENGLISH_CONTRACTIONS[lower]?.let { contraction ->
                return preserveCase(word, contraction)
            }
        } else if (lang == "ru") {
            RUSSIAN_HYPHENATED[lower]?.let { hyphenated ->
                return preserveCase(word, hyphenated)
            }
        } else {
            LANGUAGE_DIACRITIC_FIXES[lang]?.get(lower)?.let { fixed ->
                if (!rejectedForLower.orEmpty().contains(fixed)) {
                    return preserveCase(word, fixed)
                }
            }
        }
        val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null }
        val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }

        if (isKnown(lower, lang)) {
            if (midUpper) return preserveCase(word, lower)
            val realWordFix = NeuralContextEngine.checkForwardRealWordCorrection(
                word = word,
                prevWord1 = p1,
                prevWord2 = p2,
                lang = lang,
            ) { cand -> contextBonus(cand, lang, p1, p2) }
            if (realWordFix != null && rejectedForLower?.contains(realWordFix.lowercase()) != true) {
                return realWordFix
            }
            // General Gboard-style noisy-channel check for 1-edit real-word typos
            val userConfirmedHits = userWordsByLang[lang]?.get(lower) ?: 0
            val dict = getOrLoadBinaryDict(lang)
            if (dict != null && len >= 3 && userConfirmedHits < 3) {
                val origFreq = dict.getWordFrequency(lower)
                val origTapScore = dict.computeExactTapScore(lower, touchPoints, keyCenters, avgKeyWidthPx, keyBiasX = keyBiasX, keyBiasY = keyBiasY)
                if (origTapScore != Int.MIN_VALUE) {
                    val origCtx = contextBonus(lower, lang, p1, p2)
                    val origTotal = origTapScore + origCtx
                    val realMargin = when (autocorrectMode) {
                        AutocorrectMode.LIGHT -> 2800
                        AutocorrectMode.BALANCED -> 2000
                        AutocorrectMode.AGGRESSIVE -> 1400
                    }
                    val neighbors = dict.findTopCandidates(
                        lowerWord = lower,
                        touchPoints = touchPoints,
                        keyCenters = keyCenters,
                        avgKeyWidthPx = avgKeyWidthPx,
                        maxResults = 6,
                        maxEditsOverride = 1,
                        maxVisitsOverride = 1200,
                        keyBiasX = keyBiasX,
                        keyBiasY = keyBiasY,
                    )
                    if (p1 != null && NeuralOnnxEngine.isT9ProLoaded && neighbors.isNotEmpty()) {
                        val histPre = if (p2 != null) listOf(p2, p1) else listOf(p1)
                        NeuralOnnxEngine.scoreT9ContextBatch(histPre, listOf(lower) + neighbors.map { it.first })
                    }
                    var bestReal: String? = null
                    var bestRealGain = 0
                    for ((cand, baseScore) in neighbors) {
                        if (cand == lower || isBlocked(cand)) continue
                        if (rejectedForLower != null && cand in rejectedForLower) continue
                        val candCtx = contextBonus(cand, lang, p1, p2)
                        val candFreq = dict.getWordFrequency(cand)
                        val ctxDelta = candCtx - origCtx
                        val strongCtxAdvantage = ctxDelta >= 850
                        val strongFreqAdvantage = candFreq >= maxOf(1400, origFreq * 5)
                        if (!strongCtxAdvantage && !strongFreqAdvantage) continue
                        // When grammar/neural context strongly flags a mismatch (e.g. "решил купит" -> "купить"),
                        // waive exact-tap bonus handicap so omitted-letter / 1-edit inflections win cleanly.
                        val effectiveOrigTotal = if (ctxDelta >= 1600) {
                            (ln((origFreq + 1).toDouble()) * 420.0).toInt() + len * 900 + origCtx
                        } else {
                            origTotal
                        }
                        val effectiveMargin = if (ctxDelta >= 1600) (realMargin - 1100).coerceAtLeast(300) else realMargin
                        val phoneticRestore = if (ctxDelta >= 1400 && isPhoneticOrHomophone1Edit(lower, cand)) 2200 else 0
                        val candTotal = baseScore + phoneticRestore + candCtx
                        val gain = candTotal - (effectiveOrigTotal + effectiveMargin)
                        if (gain > bestRealGain) {
                            bestRealGain = gain
                            bestReal = cand
                        }
                    }
                    if (bestReal != null) {
                        return preserveCase(word, bestReal)
                    }
                }
            }
            return null
        }

        var bestWord: String? = null
        var bestScore = Int.MIN_VALUE

        // 1. Check verified user dictionary (without overpowering base dictionary)
        val langUserWords = userWordsByLang[lang]
        if (langUserWords != null) {
            val lowerTail = lower.substring(1)
            for ((cand, count) in langUserWords) {
                if (cand.isEmpty() || isBlocked(cand)) continue
                if (abs(cand.length - len) > 1) continue
                if (!(cand[0] == lower[0] || (cand.length > 1 && cand[1] == lower[0]) || cand[0] == lower[1] || cand.endsWith(lowerTail))) continue
                if (isEditDistanceOne(lower, cand)) {
                    val score = 4500 + (ln((count + 1).toDouble()) * 900.0).toInt() + contextBonus(cand, lang, p1, p2)
                    if (score > bestScore) {
                        bestScore = score
                        bestWord = cand
                    }
                }
            }
        }

        // 2. Rescore top-K spatial candidates from binary Trie using phrase & sentence context
        val topCandidates = getOrLoadBinaryDict(lang)?.findTopCandidates(
            lowerWord = lower,
            touchPoints = touchPoints,
            keyCenters = keyCenters,
            avgKeyWidthPx = avgKeyWidthPx,
            maxResults = 12,
            keyBiasX = keyBiasX,
            keyBiasY = keyBiasY,
        ).orEmpty()

        if (p1 != null && NeuralOnnxEngine.isT9ProLoaded && topCandidates.isNotEmpty()) {
            val histPre = if (p2 != null) listOf(p2, p1) else listOf(p1)
            NeuralOnnxEngine.scoreT9ContextBatch(histPre, topCandidates.map { it.first })
        }
        for ((cand, baseScore) in topCandidates) {
            if (isBlocked(cand)) continue
            if (rejectedForLower != null && cand in rejectedForLower) continue
            val total = baseScore + contextBonus(cand, lang, p1, p2)
            if (total > bestScore) {
                bestScore = total
                bestWord = cand
            }
        }

        // 3. POS-consistent inflected ending correction (declensions & conjugations) competes by score
        getOrLoadBinaryDict(lang)?.let { dict ->
            val infList = MorphologyEngine.suggestInflectedCorrections(lower, lang, dict, ::isBlocked, maxResults = 6)
            for ((inf, infBaseScore) in infList) {
                if (rejectedForLower != null && inf in rejectedForLower) continue
                val infScore = infBaseScore + contextBonus(inf, lang, p1, p2)
                if (infScore > bestScore) {
                    bestScore = infScore
                    bestWord = inf
                }
            }
        }

        // 4. Missed-space split competes only when it clearly beats any single-word candidate
        if (len >= 3) {
            val allowTypo = bestScore < 4200
            trySplitMissedSpace(lower, lang, p1, p2, touchPoints, keyCenters, avgKeyWidthPx, allowTypoSplits = allowTypo, keyBiasX = keyBiasX, keyBiasY = keyBiasY)?.let { (split, splitScore) ->
                val requiredScore = if (bestWord != null) bestScore + 350 else Int.MIN_VALUE
                if (splitScore > requiredScore) {
                    bestScore = splitScore
                    bestWord = split
                }
            }
        }

        if (wrongLayoutTargetLang != null && len >= 3 && (bestWord == null || bestScore < 5000)) {
            translitWrongLayout(lower, lang)?.let { (mapped, targetLang) ->
                if (targetLang == wrongLayoutTargetLang && !isBlocked(mapped) && isKnown(mapped, targetLang)) {
                    return preserveCase(word, mapped)
                }
            }
        }

        val minScore = if (len <= 2) autocorrectMode.minUnknownScore + 800 else autocorrectMode.minUnknownScore
        if (bestScore < minScore) return null
        val userOrigHits = userWordsByLang[lang]?.get(lower) ?: 0
        if (userOrigHits > 0) {
            val origScore = 4500 + (ln((userOrigHits + 1).toDouble()) * 900.0).toInt() + contextBonus(lower, lang, p1, p2)
            if (bestScore - origScore < autocorrectMode.marginDelta) return null
        }
        val result = bestWord ?: return null
        return preserveCase(word, result)
    }

    internal fun preserveCase(original: String, corrected: String): String {
        if (corrected.startsWith("i'") || corrected.startsWith("I'")) {
            return "I" + corrected.substring(1)
        }
        if (original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } && original.any { it.isLetter() }) {
            return corrected.uppercase()
        }
        val base = if (original.firstOrNull()?.isUpperCase() == true) {
            corrected.lowercase().replaceFirstChar { it.uppercase() }
        } else {
            corrected.lowercase()
        }
        if (' ' in base && corrected.any { it == 'I' }) {
            return base.split(' ').joinToString(" ") { token ->
                if (token == "i") "I" else token
            }
        }
        return base
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false

        if (la == lb) {
            var diffs = 0
            var firstDiff = -1
            for (i in 0 until la) {
                if (a[i] != b[i]) {
                    diffs++
                    if (diffs == 1) {
                        firstDiff = i
                    } else if (diffs == 2) {
                        return i == firstDiff + 1 &&
                            a[firstDiff] == b[i] &&
                            a[i] == b[firstDiff] &&
                            a.regionMatches(i + 1, b, i + 1, la - i - 1)
                    } else {
                        return false
                    }
                }
            }
            return diffs == 1
        }

        val shorter = if (la < lb) a else b
        val longer = if (la < lb) b else a
        val sLen = shorter.length
        val lLen = longer.length
        var i = 0
        var j = 0
        var skipped = false
        while (i < sLen && j < lLen) {
            if (shorter[i] != longer[j]) {
                if (skipped) return false
                skipped = true
                j++
            } else {
                i++
                j++
            }
        }
        return true
    }

    fun getUserWordCount(): Int = userWordsByLang.values.sumOf { it.size }

    fun hasExtendedDict(lang: String): Boolean = BuildConfig.IS_OFFLINE_BUILD || File(downloadedDir, "${lang}_ext.txt").exists()

    fun getDownloadedExtendedLangs(): List<String> = SUPPORTED_LANGS.filter { hasExtendedDict(it) }

    fun syncDisabledExtendedLangs(disabled: Set<String>) {
        disabledExtendedLangs.clear()
        disabledExtendedLangs.addAll(disabled)
    }

    suspend fun setExtendedDictEnabled(lang: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        if (enabled) {
            disabledExtendedLangs.remove(lang)
        } else {
            disabledExtendedLangs.add(lang)
        }
        loadMutex.withLock {
            ensureBinaryDict(lang, forceRebuild = true)
        }
    }

    suspend fun deleteExtendedDictionary(lang: String) = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD) return@withContext
        disabledExtendedLangs.remove(lang)
        val extFile = File(downloadedDir, "${lang}_ext.txt")
        if (extFile.exists()) extFile.delete()
        loadMutex.withLock {
            ensureBinaryDict(lang, forceRebuild = true)
        }
    }

    private fun openWithRedirects(initialUrl: String): HttpURLConnection {
        var current = initialUrl
        for (hop in 0 until 8) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SereneType-Android/1.2.5")
                setRequestProperty("Accept", "*/*")
            }
            val code = try {
                conn.connect()
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    suspend fun downloadExtendedDictionary(
        lang: String,
        onProgress: (Float?) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD) return@withContext false
        val remoteCode = if (lang == "zh") "zh_cn" else lang
        val urls = if (lang in SUPPORTED_LANGS || lang in KeyboardLayouts.languages) {
            listOf(
                "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remoteCode/${remoteCode}_full.txt",
                "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remoteCode/${remoteCode}_50k.txt"
            )
        } else {
            return@withContext false
        }

        for (url in urls) {
            val ok = runCatching {
                val conn = openWithRedirects(url)
                val extFile = File(downloadedDir, "${lang}_ext.txt")
                val tmpFile = File(downloadedDir, "${lang}_ext.tmp")
                var linesWritten = 0
                try {
                    if (conn.responseCode !in 200..299) {
                        return@runCatching false
                    }
                    withContext(Dispatchers.Main) { onProgress(0f) }
                    conn.inputStream.bufferedReader().use { reader ->
                        tmpFile.bufferedWriter().use { writer ->
                            while (linesWritten < MAX_EXT_WORDS) {
                                val line = reader.readLine() ?: break
                                if (line.isNotBlank()) {
                                    writer.write(line)
                                    writer.newLine()
                                    linesWritten++
                                    if (linesWritten % 3000 == 0) {
                                        val p = (linesWritten.toFloat() / MAX_EXT_WORDS.toFloat()).coerceIn(0f, 0.92f)
                                        withContext(Dispatchers.Main) { onProgress(p) }
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                if (linesWritten < 500) {
                    tmpFile.delete()
                    return@runCatching false
                }
                if (extFile.exists()) extFile.delete()
                if (!tmpFile.renameTo(extFile)) {
                    tmpFile.delete()
                    return@runCatching false
                }
                disabledExtendedLangs.remove(lang)
                loadMutex.withLock {
                    ensureBinaryDict(lang, forceRebuild = true)
                }
                withContext(Dispatchers.Main) { onProgress(1f) }
                true
            }.getOrElse { t ->
                if (t is CancellationException) throw t
                false
            }
            if (ok) return@withContext true
        }
        false
    }

    suspend fun importDictionaryFromUri(uri: Uri, lang: String): Boolean = withContext(Dispatchers.IO) {
        if (lang !in SUPPORTED_LANGS) return@withContext false
        val target = File(downloadedDir, "${lang}_ext.txt")
        val tmp = File(downloadedDir, "${lang}_ext.txt.tmp")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            } ?: return@withContext false
            if (!tmp.exists() || tmp.length() < 16L) {
                tmp.delete()
                return@withContext false
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return@withContext false
            }
            disabledExtendedLangs.remove(lang)
            ensureBinaryDict(lang, forceRebuild = true)
            true
        }.getOrElse {
            tmp.delete()
            false
        }
        ok
    }
}
