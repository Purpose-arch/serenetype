package com.serenetype.keyboard.data

import androidx.compose.runtime.Immutable

@Immutable
data class LanguageLayout(
    val code: String,
    val displayName: String,
    val spaceLabel: String,
    val rows: List<List<String>>,
    val shiftRows: List<List<String>>? = null,
    val hasShift: Boolean = true,
    val isRtl: Boolean = false
)

@Immutable
data class EmojiCategory(
    val id: String,
    val title: String,
    val emojis: List<String>
)

object KeyboardLayouts {

    val languages: Map<String, LanguageLayout> = linkedMapOf(
        "en" to LanguageLayout(
            code = "en",
            displayName = "english",
            spaceLabel = "space",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "ru" to LanguageLayout(
            code = "ru",
            displayName = "russian",
            spaceLabel = "пробел",
            rows = listOf(
                listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
                listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                listOf("SHIFT", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "BACK")
            )
        ),
        "uk" to LanguageLayout(
            code = "uk",
            displayName = "ukrainian",
            spaceLabel = "пробіл",
            rows = listOf(
                listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ї"),
                listOf("ф", "і", "в", "а", "п", "р", "о", "л", "д", "ж", "є"),
                listOf("SHIFT", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "ґ", "BACK")
            )
        ),
        "es" to LanguageLayout(
            code = "es",
            displayName = "spanish",
            spaceLabel = "espacio",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "fr" to LanguageLayout(
            code = "fr",
            displayName = "french",
            spaceLabel = "espace",
            rows = listOf(
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("SHIFT", "w", "x", "c", "v", "b", "n", "'", "BACK")
            )
        ),
        "de" to LanguageLayout(
            code = "de",
            displayName = "german",
            spaceLabel = "leerzeichen",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("SHIFT", "y", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "pt" to LanguageLayout(
            code = "pt",
            displayName = "portuguese",
            spaceLabel = "espaço",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ç"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "it" to LanguageLayout(
            code = "it",
            displayName = "italian",
            spaceLabel = "spazio",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "ar" to LanguageLayout(
            code = "ar",
            displayName = "arabic",
            spaceLabel = "مسافة",
            hasShift = false,
            isRtl = true,
            rows = listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ", "BACK")
            )
        ),
        "hi" to LanguageLayout(
            code = "hi",
            displayName = "hindi",
            spaceLabel = "स्पेस",
            rows = listOf(
                listOf("ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज", "ड"),
                listOf("ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च", "ट"),
                listOf("SHIFT", "ं", "म", "न", "व", "ल", "स", "य", "श", "ष", "BACK")
            ),
            shiftRows = listOf(
                listOf("औ", "ऐ", "आ", "ई", "ऊ", "भ", "ङ", "घ", "ध", "झ", "ढ"),
                listOf("ओ", "ए", "अ", "इ", "उ", "फ", "ऱ", "ख", "थ", "छ", "ठ"),
                listOf("SHIFT", "ँ", "ण", "ऩ", "ळ", "ज्ञ", "क्ष", "त्र", "श्र", "ः", "BACK")
            )
        ),
        "zh" to LanguageLayout(
            code = "zh",
            displayName = "chinese (pinyin)",
            spaceLabel = "空格",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        )
    ) + ExtendedLanguageLayouts.all

    val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    val numpadRows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "BACK")
    )

    val symbolsPage1 = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("-", "/", ":", ";", "(", ")", "$", "&", "@"),
        listOf("ALT_SYM", "*", "\"", "‘", ".", ",", "!", "?", "BACK")
    )

    val symbolsPage2 = listOf(
        listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "="),
        listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"),
        listOf("ALT_123", "`", "√", "π", "÷", "×", "¶", "∆", "°", "BACK")
    )

    val altChars: Map<String, List<String>> = mapOf(
        "е" to listOf("ё", "є"),
        "и" to listOf("й", "і", "ї"),
        "г" to listOf("ґ"),
        "ь" to listOf("ъ"),
        "a" to listOf("á", "à", "â", "ä", "ã", "å", "æ"),
        "o" to listOf("ó", "ò", "ô", "ö", "õ", "ø", "œ"),
        "u" to listOf("ú", "ù", "û", "ü"),
        "e" to listOf("é", "è", "ê", "ë"),
        "i" to listOf("í", "ì", "î", "ï"),
        "n" to listOf("ñ", "ń"),
        "c" to listOf("ç", "č", "ć"),
        "s" to listOf("ß", "š", "ś"),
        "y" to listOf("ÿ", "ý"),
        "z" to listOf("ž", "ź", "ż"),
        // Arabic variants & harakat
        "ا" to listOf("أ", "إ", "آ", "ٱ"),
        "ه" to listOf("ة"),
        "ي" to listOf("ى", "ئ"),
        "و" to listOf("ؤ"),
        "ت" to listOf("ة"),
        "د" to listOf("ذ"),
        "ل" to listOf("لا", "لأ", "لإ", "لآ"),
        "ك" to listOf("گ"),
        "ج" to listOf("چ"),
        "ء" to listOf("َ", "ُ", "ِ", "ّ", "ْ", "ً", "ٌ", "ٍ"),
        // Hindi Devanagari variants & nukta
        "ा" to listOf("ॉ", "ॅ"),
        "ि" to listOf("ी"),
        "ु" to listOf("ू", "ृ"),
        "े" to listOf("ै"),
        "ो" to listOf("ौ"),
        "क" to listOf("क़"),
        "ख" to listOf("ख़"),
        "ग" to listOf("ग़"),
        "ज" to listOf("ज़"),
        "ड" to listOf("ड़"),
        "ढ" to listOf("ढ़"),
        "फ" to listOf("फ़"),
        "ं" to listOf("ँ", "ः"),
        "्" to listOf("़"),
        // Punctuation & symbols
        "?" to listOf("¿", "؟"),
        "!" to listOf("¡"),
        "-" to listOf("—", "–", "•"),
        "\"" to listOf("«", "»", "„", "“", "「", "」"),
        "$" to listOf("€", "£", "¥", "₹", "₽", "₴"),
        "‘" to listOf("'", "’", "`"),
        "'" to listOf("‘", "’", "`")
    )

    val emojiCategories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "smileys",
            title = "smileys & people",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂",
                "🙂", "🙃", "🫠", "😉", "😊", "😇", "🥰", "😍",
                "🤩", "😘", "😗", "☺️", "😚", "😙", "🥲", "😋",
                "😛", "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🫢",
                "🫣", "🤫", "🤔", "🫡", "🤐", "🤨", "😐", "😑",
                "😶", "🫥", "😶‍🌫️", "😏", "😒", "🙄", "😬", "😮‍💨",
                "🤥", "🫨", "😌", "😔", "😪", "🤤", "😴", "😷",
                "🤒", "🤕", "🤢", "🤮", "🤧", "🥵", "🥶", "🥴",
                "😵", "😵‍💫", "🤯", "🤠", "🥳", "🥸", "😎", "🤓",
                "🧐", "😕", "🫤", "😟", "🙁", "☹️", "😮", "😯",
                "😲", "😳", "🥺", "🥹", "😦", "😧", "😨", "😰",
                "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓",
                "😩", "😫", "🥱", "😤", "😡", "😠", "🤬", "😈",
                "👿", "💀", "☠️", "💩", "🤡", "👹", "👺", "👻",
                "👽", "👾", "🤖", "😺", "😸", "😹", "😻", "😼",
                "👋", "🤚", "🖐️", "✋", "🖖", "🫱", "🫲", "🫳",
                "🫴", "👌", "🤌", "🤏", "✌️", "🤞", "🫰", "🤟",
                "🤘", "🤙", "👈", "👉", "👆", "🖕", "👇", "☝️",
                "🫵", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏",
                "🙌", "🫶", "👐", "🤲", "🤝", "🙏", "✍️", "💅",
                "💪", "🧠", "🫀", "👀", "👁️", "👅", "👄", "🫦"
            )
        ),
        EmojiCategory(
            id = "nature",
            title = "animals & nature",
            emojis = listOf(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼",
                "🐻‍❄️", "🐨", "🐯", "🦁", "🐮", "🐷", "🐽", "🐸",
                "🐵", "🙈", "🙉", "🙊", "🐒", "🐔", "🐧", "🐦",
                "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦇", "🐺",
                "🐗", "🐴", "🦄", "🐝", "🪱", "🐛", "🦋", "🐌",
                "🐞", "🐜", "🪰", "🪲", "🪳", "🦟", "🐢", "🐍",
                "🦎", "🦖", "🦕", "🐙", "🦑", "🦐", "🦞", "🦀",
                "🐡", "🐠", "🐟", "🐬", "🐳", "🐋", "🦈", "🐊",
                "🐘", "🦒", "🦓", "🦍", "🦧", "🦛", "🦏", "🐪",
                "🐫", "🦘", "🦬", "🐃", "🐄", "🐎", "🐖", "🐏",
                "🐑", "🦙", "🐐", "🦌", "🐕", "🐩", "🐈", "🐈‍⬛",
                "🪿", "🦢", "🕊️", "🐇", "🦝", "🦨", "🦡", "🦫",
                "🌸", "🪷", "🏵️", "🌹", "🥀", "🌺", "🌻", "🌼",
                "🌷", "🪻", "🌱", "🪴", "🌲", "🌳", "🌴", "🌵",
                "🌾", "🌿", "☘️", "🍀", "🍁", "🍂", "🍃", "🍄",
                "☀️", "🌤️", "⛅", "🌥️", "☁️", "🌦️", "🌧️", "⛈️",
                "🌩️", "🌨️", "❄️", "☃️", "⛄", "🌬️", "💨", "⚡",
                "🔥", "💧", "🌊", "🌈", "🌙", "⭐", "🌟", "✨"
            )
        ),
        EmojiCategory(
            id = "food",
            title = "food & drink",
            emojis = listOf(
                "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇",
                "🍓", "🫐", "🍈", "🍒", "🍑", "🥭", "🍍", "🥥",
                "🥝", "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌶️",
                "🫑", "🌽", "🥕", "🫒", "🧄", "🧅", "🥔", "🍠",
                "🥐", "🥖", "🫓", "🥨", "🥯", "🥞", "🧇", "🧀",
                "🍖", "🍗", "🥩", "🥓", "🍔", "🍟", "🍕", "🌭",
                "🥪", "🌮", "🌯", "🫔", "🥙", "🧆", "🥚", "🍳",
                "🥘", "🍲", "🫕", "🥣", "🥗", "🍿", "🧈", "🧂",
                "🍱", "🍘", "🍙", "🍚", "🍛", "🍜", "🍝", "🍠",
                "🍢", "🍣", "🍤", "🍥", "🥮", "🍡", "🥟", "🥠",
                "🍦", "🍧", "🍨", "🍩", "🍪", "🎂", "🍰", "🧁",
                "🥧", "🍫", "🍬", "🍭", "🍮", "🍯", "🍼", "🥛",
                "☕", "🫖", "🍵", "🍶", "🍾", "🍷", "🍸", "🍹",
                "🍺", "🍻", "🥂", "🥃", "🥤", "🧋", "🧃", "🧉"
            )
        ),
        EmojiCategory(
            id = "activities",
            title = "activities",
            emojis = listOf(
                "⚽", "🏀", "🏈", "⚾", "🥎", "🎾", "🏐", "🏉",
                "🥏", "🎱", "🪀", "🏓", "🏸", "🏒", "🏑", "🥍",
                "🏏", "🪃", "🥅", "⛳", "🪁", "🏹", "🎣", "🤿",
                "🥊", "🥋", "🎽", "🛹", "🛼", "🛷", "⛸️", "🥌",
                "🎿", "⛷️", "🏂", "🏋️", "🤸", "🧘", "🏄", "🏊",
                "🚴", "🚵", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️",
                "🎫", "🎟️", "🎭", "🎨", "🎬", "🎤", "🎧", "🎼",
                "🎹", "🥁", "🎷", "🎺", "🎸", "🎻", "🎲", "♟️",
                "🎯", "🎳", "🎮", "🕹️", "🎰", "🧩", "🎉", "🎊"
            )
        ),
        EmojiCategory(
            id = "travel",
            title = "travel & places",
            emojis = listOf(
                "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑",
                "🚒", "🚐", "🛻", "🚚", "🚛", "🚜", "🛵", "🏍️",
                "🚲", "🛴", "🚨", "🚔", "🚍", "🚘", "🚖", "🚡",
                "🚠", "🚟", "🚃", "🚋", "🚞", "🚝", "🚄", "🚅",
                "🚈", "🚂", "🚆", "🚇", "🚊", "🚉", "✈️", "🛫",
                "🛬", "🛩️", "💺", "🛰️", "🚀", "🛸", "🚁", "🛶",
                "⛵", "🚤", "🛥️", "🛳️", "⛴️", "🚢", "⚓", "⛽",
                "🚧", "🚦", "🚥", "🗺️", "🗽", "🗼", "🏰", "🏯",
                "🏟️", "🎡", "🎢", "🎠", "⛲", "⛱️", "🏖️", "🏝️",
                "🏜️", "🌋", "⛰️", "🏔️", "🗻", "🏕️", "⛺", "🏠",
                "🏡", "🏘️", "🏢", "🏬", "🏭", "🏥", "🏦", "🏨"
            )
        ),
        EmojiCategory(
            id = "objects",
            title = "objects",
            emojis = listOf(
                "⌚", "📱", "📲", "💻", "⌨️", "🖥️", "🖨️", "🖱️",
                "🖲️", "🕹️", "💾", "💿", "📀", "📷", "📸", "📹",
                "🎥", "📽️", "🎞️", "📞", "☎️", "📟", "📠", "📺",
                "📻", "🎙️", "🎚️", "🎛️", "🧭", "⏱️", "⏲️", "⏰",
                "⏳", "📡", "🔋", "🪫", "🔌", "💡", "🔦", "🕯️",
                "💸", "💵", "💴", "💶", "💷", "🪙", "💰", "💳",
                "💎", "⚖️", "🪜", "🧰", "🪛", "🔧", "🔨", "⚒️",
                "🛠️", "⛏️", "🪚", "🔩", "⚙️", "🔗", "⛓️", "🧲",
                "🔒", "🔓", "🔑", "🗝️", "📌", "📍", "📎", "✂️",
                "📝", "✏️", "✒️", "📅", "📆", "📊", "📈", "📉",
                "📁", "📂", "📦", "📫", "🎁", "🎈", "🎀", "🪞"
            )
        ),
        EmojiCategory(
            id = "symbols",
            title = "symbols",
            emojis = listOf(
                "❤️", "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜",
                "🖤", "🩶", "🤍", "🤎", "💔", "❤️‍🔥", "❤️‍🩹", "❣️",
                "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟",
                "✅", "❌", "⭕", "🛑", "⛔", "📛", "🚫", "💯",
                "💢", "♨️", "❗", "❕", "❓", "❔", "‼️", "⁉️",
                "⚠️", "🔱", "⚜️", "♻️", "✳️", "✴️", "❇️", "💠",
                "🌐", "💤", "🎵", "🎶", "➕", "➖", "➗", "✖️",
                "♾️", "💲", "💱", "™️", "©️", "®️", "🔘", "🔴",
                "🟠", "🟡", "🟢", "🔵", "🟣", "⚫", "⚪", "🟤",
                "🔺", "🔻", "🔸", "🔹", "🔶", "🔷", "▪️", "▫️"
            )
        ),
        EmojiCategory(
            id = "flags",
            title = "flags",
            emojis = listOf(
                "🏁", "🚩", "🎌", "🏴", "🏳️", "🏳️‍🌈", "🏳️‍⚧️", "🏴‍☠️",
                "🇺🇸", "🇷🇺", "🇺🇦", "🇬🇧", "🇩🇪", "🇫🇷", "🇪🇸", "🇮🇹",
                "🇵🇹", "🇳🇱", "🇧🇪", "🇨🇭", "🇦🇹", "🇵🇱", "🇨🇿", "🇸🇰",
                "🇸🇪", "🇳🇴", "🇫🇮", "🇩🇰", "🇮🇪", "🇬🇷", "🇹🇷", "🇬🇪",
                "🇦🇲", "🇦🇿", "🇧🇾", "🇰🇿", "🇺🇿", "🇰🇬", "🇹🇯", "🇹🇲",
                "🇲🇩", "🇱🇹", "🇱🇻", "🇪🇪", "🇷🇴", "🇭🇺", "🇧🇬", "🇷🇸",
                "🇭🇷", "🇸🇮", "🇯🇵", "🇰🇷", "🇨🇳", "🇹🇼", "🇭🇰", "🇮🇳",
                "🇵🇰", "🇮🇩", "🇹🇭", "🇻🇳", "🇵🇭", "🇲🇾", "🇸🇬", "🇦🇺",
                "🇳🇿", "🇨🇦", "🇲🇽", "🇧🇷", "🇦🇷", "🇨🇱", "🇨🇴", "🇵🇪",
                "🇮🇱", "🇦🇪", "🇸🇦", "🇪🇬", "🇿🇦", "🇳🇬", "🇪🇺", "🇺🇳"
            )
        )
    )
}
