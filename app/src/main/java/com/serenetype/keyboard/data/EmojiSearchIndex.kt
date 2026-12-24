package com.serenetype.keyboard.data

import java.util.Locale

import android.icu.lang.UCharacter

/**
 * Trilingual (EN + RU + UK) keyword index + ICU Unicode name fallback for fast offline emoji search.
 */
internal object EmojiSearchIndex {

    private val KEYWORD_MAP: Map<String, List<String>> = mapOf(
        // Smileys & emotions
        "smile улыбка радость счастье посмішка радість щастя" to listOf("😀", "😃", "😄", "😁", "😆", "😊", "🙂", "☺️", "🥹"),
        "laugh смех ржач lol хаха ахах сміх" to listOf("😂", "🤣", "😆", "😹"),
        "love любовь влюблен обожаю кохання люблю" to listOf("😍", "🥰", "😘", "😗", "😚", "❤️", "🩷", "💕", "💖", "💘", "🫶"),
        "heart сердце сердечко серце" to listOf("❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜", "🖤", "🤍", "🤎", "💔", "❤️‍🔥", "💖", "💗", "💓", "💞", "💝"),
        "cry слезы плач грусть печаль сльози сум" to listOf("😢", "😭", "😥", "😓", "🥺", "🥹", "😔", "😞", "💔"),
        "angry злость гнев ярость бесит злість гнів" to listOf("😠", "😡", "🤬", "😤", "😈", "👿"),
        "cool крутой очки круто" to listOf("😎", "🤓", "🧐", "🥳", "🤠"),
        "think думать мысль вопрос думаю думка" to listOf("🤔", "🧐", "🤨", "💭"),
        "shock шок удивление офигеть вау" to listOf("😱", "😨", "😰", "🤯", "😳", "😮", "😯", "😲", "🫠"),
        "sleep сон спать устал сонный втома" to listOf("😴", "😪", "🥱", "🫠", "🛏️"),
        "sick болезнь плохо тошнит температура хвороба" to listOf("😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🥴", "😵", "😵‍💫"),
        "wink подмигнуть язык прикол" to listOf("😉", "😜", "🤪", "😝", "😛", "😏"),
        "kiss поцелуй чмок губы поцілунок" to listOf("😘", "😗", "😚", "😙", "💋", "🫦"),
        "hug объятия обнимаю обійми" to listOf("🤗", "🫶", "🫂"),
        "embarrassed стыд неловко смущение сором" to listOf("😳", "🫣", "😬", "🫠", "😅"),
        "silent тихо секрет молчу тиша" to listOf("🤫", "🤐", "😶", "😶‍🌫️"),
        "neutral покерфейс безразлично ну такое" to listOf("😐", "😑", "🫥", "🙄", "😒"),
        "hot жарко жара огонь спека" to listOf("🥵", "🔥", "☀️", "🌶️"),
        "cold холод мороз замерз зима" to listOf("🥶", "❄️", "☃️", "⛄", "🧊"),
        "party праздник вечеринка салют др день рождения свято" to listOf("🥳", "🎉", "🎊", "🎈", "🎁", "🎂", "🍾", "🥂"),
        "ghost призрак череп скелет хэллоуин смерть" to listOf("👻", "💀", "☠️", "👽", "👾", "🤖", "🎃"),
        "clown клоун какашка кринж" to listOf("🤡", "💩"),
        "angel devil ангел черт демон" to listOf("😇", "😈", "👿", "👼"),

        // Hands & gestures
        "ok окей класс палец вверх лайк супер" to listOf("👍", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙", "✅"),
        "dislike дизлайк плохо отстой" to listOf("👎", "❌", "🚫"),
        "clap аплодисменты браво спасибо молю пожалуйста дякую" to listOf("👏", "🙌", "🙏", "🤝", "🫶"),
        "wave привет пока рука дай пять привіт" to listOf("👋", "🤚", "🖐️", "✋", "🫡", "✌️"),
        "point палец туда сюда вверх вниз" to listOf("👆", "👇", "👈", "👉", "☝️", "🫵"),
        "muscle сила спорт кач бицепс" to listOf("💪", "🏋️", "🏆", "🥇"),
        "eyes глаза смотреть вижу очі" to listOf("👀", "👁️", "🫣"),
        "brain мозг ум думы" to listOf("🧠", "💡", "🎓"),

        // Animals & nature
        "cat кот кошка котик кіт кішка" to listOf("🐱", "😺", "😸", "😹", "😻", "😼", "🐈", "🐈‍⬛"),
        "dog собака пес щенок песик" to listOf("🐶", "🐕", "🐩", "🐺", "🦊"),
        "bear медведь панда коала ведмідь" to listOf("🐻", "🐻‍❄️", "🐼", "🐨"),
        "monkey обезьяна макака" to listOf("🐵", "🙈", "🙉", "🙊", "🐒"),
        "lion tiger лев тигр леопард" to listOf("🦁", "🐯", "🐆"),
        "horse pig cow лошадь конь свинья корова" to listOf("🐴", "🦄", "🐷", "🐮", "🐐", "🐑"),
        "bird птица утка сова орел голубь пингвин птах" to listOf("🐦", "🐧", "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦢", "🕊️"),
        "fish shark whale рыба акула кит дельфин море риба" to listOf("🐟", "🐠", "🐡", "🦈", "🐳", "🐋", "🐬", "🐙", "🦀"),
        "bug bee butterfly жук пчела бабочка паук комар" to listOf("🐛", "🦋", "🐝", "🐞", "🕷️", "🦟"),
        "flower цветок роза букет тюльпан квітка" to listOf("🌸", "🪷", "🏵️", "🌹", "🥀", "🌺", "🌻", "🌼", "🌷", "🪻", "💐"),
        "tree дерево лес лист клевер кактус" to listOf("🌲", "🌳", "🌴", "🌵", "🌿", "☘️", "🍀", "🍁", "🍂", "🍃"),
        "sun солнце погода тепло лето сонце" to listOf("☀️", "🌤️", "⛅", "🌈", "🌅"),
        "rain дождь гроза молния дощ" to listOf("🌧️", "⛈️", "🌩️", "⚡", "☔", "💧", "🌊"),
        "snow снег зима лед сніг" to listOf("❄️", "🌨️", "☃️", "⛄", "🧊"),
        "moon ночь луна звезда космос ніч місяць зірка" to listOf("🌙", "🌕", "⭐", "🌟", "✨", "🌌", "🪐", "🚀"),
        "fire огонь пламя вогонь" to listOf("🔥", "💥", "✨", "🧨", "🕯️"),

        // Food & drink
        "coffee кофе чай напиток кава" to listOf("☕", "🫖", "🍵", "🧋", "🥤", "🧃", "🥛"),
        "beer пиво вино алкоголь шампанское коктейль" to listOf("🍺", "🍻", "🥂", "🍷", "🍸", "🍹", "🍾", "🥃"),
        "food еда пицца бургер обед ужин їжа" to listOf("🍔", "🍟", "🍕", "🌭", "🥪", "🌮", "🌯", "🍗", "🥩", "🍝", "🍜", "🍣", "🥗", "🍳"),
        "sweet сладкое торт десерт шоколад мороженое конфета торт солодке" to listOf("🍰", "🎂", "🧁", "🍩", "🍪", "🍫", "🍬", "🍭", "🍦", "🍨", "🧇", "🥞"),
        "fruit фрукты яблоко банан клубника арбуз виноград вишня яблуко" to listOf("🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🍒", "🍑", "🥭", "🍍", "🥝"),
        "veg овощи авокадо помидор картошка" to listOf("🥑", "🍅", "🥒", "🥕", "🌽", "🥔", "🥦", "🧄", "🧅", "🌶️"),

        // Travel, tech, work, objects & symbols
        "car машина авто такси автобус поезд метро самолет ракета" to listOf("🚗", "🚕", "🚙", "🚌", "🏎️", "🚓", "🚑", "🚒", "🚆", "🚇", "✈️", "🚀", "🛸"),
        "home дом квартира здание офис работа дім робота" to listOf("🏠", "🏡", "🏢", "🏥", "🏫", "💻", "🖥️", "⌨️", "💼"),
        "phone телефон звонок сообщение чат смс письмо почта" to listOf("📱", "📲", "📞", "☎️", "💬", "💭", "📩", "📧", "📝"),
        "camera photo фото камера видео кино" to listOf("📷", "📸", "📹", "🎥", "🎬", "🖼️"),
        "music музыка песня звук наушники гитара пісня" to listOf("🎵", "🎶", "🎧", "🎤", "🎸", "🎹", "🥁", "🎺", "🎻"),
        "money деньги доллар евро рубль гривна карта банк гроші" to listOf("💸", "💵", "💶", "💷", "🪙", "💰", "💳", "💎", "🏦"),
        "time время часы будильник календарь час годинник" to listOf("⌚", "⏱️", "⏲️", "⏰", "⏳", "📅", "📆"),
        "lock замок пароль ключ безопасность" to listOf("🔒", "🔓", "🔐", "🔑", "🗝️", "🛡️"),
        "tool инструмент молоток ключ гаечный ремонт" to listOf("🔧", "🔨", "🛠️", "⚙️", "🔩", "✂️", "📌", "📎"),
        "book книга учеба школа диплом заметка" to listOf("📖", "📚", "📓", "✏️", "🖊️", "🎓", "📝"),
        "gift подарок коробка сюрприз подарунок" to listOf("🎁", "🎀", "🎈", "🎉"),
        "game игра геймпад кубик спорт мяч футбол баскетбол победа медаль гра" to listOf("🎮", "🕹️", "🎲", "⚽", "🏀", "🏈", "🎾", "🏆", "🥇", "🥈", "🥉"),
        "med медицина врач таблетка укол больница" to listOf("💊", "💉", "🩺", "🩹", "🏥"),
        "check галочка да нет крестик стоп внимание вопрос восклицательный знак" to listOf("✅", "❌", "⭕", "🚫", "💯", "⚠️", "❗", "❓", "‼️", "⁉️"),
        "arrow стрелка вверх вниз влево вправо" to listOf("⬆️", "⬇️", "⬅️", "➡️", "↗️", "↘️", "🔄", "↩️"),
        "flag флаг страна украина россия сша германия прапор" to listOf("🇺🇦", "🇷🇺", "🇺🇸", "🇬🇧", "🇩🇪", "🇫🇷", "🇵🇱", "🇪🇸", "🇮🇹", "🇯🇵", "🇨🇳", "🏁")
    )

    private val KEYWORD_ENTRIES: List<Triple<String, List<String>, List<String>>> = KEYWORD_MAP.map { (tags, emojis) ->
        Triple(tags, tags.split(' '), emojis)
    }

    private val EXACT_KEYWORD_EMOJI: Map<String, String> by lazy {
        HashMap<String, String>(256).apply {
            for ((_, words, emojis) in KEYWORD_ENTRIES) {
                val top = emojis.firstOrNull() ?: continue
                for (w in words) {
                    if (w.length >= 3 && !containsKey(w)) put(w, top)
                }
            }
        }
    }

    fun matchExactKeyword(word: String): String? {
        val norm = word.trim().lowercase(Locale.ROOT)
        if (norm.length < 3) return null
        return EXACT_KEYWORD_EMOJI[norm]
    }

    private val unicodeNameIndex: List<Pair<String, String>> by lazy {
        val out = ArrayList<Pair<String, String>>(512)
        val seen = HashSet<String>(512)
        for (cat in KeyboardLayouts.emojiCategories) {
            for (emoji in cat.emojis) {
                if (!seen.add(emoji)) continue
                val sb = StringBuilder()
                var i = 0
                while (i < emoji.length) {
                    val cp = emoji.codePointAt(i)
                    i += Character.charCount(cp)
                    if (cp == 0xFE0F || cp == 0x200D) continue
                    val name = runCatching { UCharacter.getName(cp) }.getOrNull()
                    if (!name.isNullOrEmpty()) {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(name.lowercase(Locale.ROOT))
                    }
                }
                if (sb.isNotEmpty()) {
                    out.add(emoji to sb.toString())
                }
            }
        }
        out
    }

    fun search(query: String, recentFallback: List<String> = emptyList()): List<String> {
        val raw = query.trim().lowercase(Locale.ROOT)
        if (raw.isEmpty()) {
            return if (recentFallback.isNotEmpty()) recentFallback else {
                KeyboardLayouts.emojiCategories.firstOrNull()?.emojis?.take(24).orEmpty()
            }
        }
        val tokens = raw.split(' ').filter { it.isNotBlank() }
        val out = LinkedHashSet<String>(32)

        val exactMatches = LinkedHashSet<String>(16)
        val prefixMatches = LinkedHashSet<String>(16)
        val subMatches = LinkedHashSet<String>(16)
        for ((tags, words, emojis) in KEYWORD_ENTRIES) {
            when {
                tokens.all { tok -> words.any { it == tok } } -> exactMatches.addAll(emojis)
                tokens.all { tok -> words.any { it.startsWith(tok) } } -> prefixMatches.addAll(emojis)
                tokens.all { tok -> tags.contains(tok) } -> subMatches.addAll(emojis)
            }
        }
        out.addAll(exactMatches)
        out.addAll(prefixMatches)
        out.addAll(subMatches)

        if (out.size < 16) {
            for ((emoji, uName) in unicodeNameIndex) {
                if (tokens.all { tok -> uName.contains(tok) }) {
                    out.add(emoji)
                    if (out.size >= 32) break
                }
            }
        }

        if (out.isEmpty()) {
            for (cat in KeyboardLayouts.emojiCategories) {
                if (tokens.any { tok -> cat.title.contains(tok) }) {
                    out.addAll(cat.emojis.take(18))
                }
            }
        }
        return out.toList()
    }
}
