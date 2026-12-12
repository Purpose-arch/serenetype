package com.serenetype.keyboard.nlp

internal object GrammarContextTables {

    internal val RU_SKIP_ADVERBS = setOf(
        "не", "уже", "тоже", "еще", "ещё", "всегда", "никогда", "часто", "иногда",
        "редко", "просто", "очень", "сейчас", "теперь", "потом", "скоро", "сразу",
        "вчера", "сегодня", "завтра", "точно", "конечно", "наверное", "наверно",
        "почти", "совсем", "вообще", "быстро", "долго", "опять", "снова", "тут", "там"
    )

    internal val UK_SKIP_ADVERBS = setOf(
        "не", "вже", "теж", "ще", "завжди", "ніколи", "часто", "іноді", "інколи",
        "просто", "дуже", "зараз", "тепер", "потім", "скоро", "одразу",
        "вчора", "сьогодні", "завтра", "точно", "звичайно", "напевно", "мабуть",
        "майже", "зовсім", "взагалі", "швидко", "довго", "знову", "тут", "там"
    )

    internal val RU_INFINITIVE_TRIGGERS = setOf(
        "хочу", "хочешь", "хочет", "хотим", "хотите", "хотят", "хотел", "хотела", "хотели",
        "могу", "можешь", "может", "можем", "можете", "могут", "мог", "могла", "могли",
        "буду", "будешь", "будет", "будем", "будете", "будут",
        "стану", "станешь", "станет", "станем", "станете", "станут",
        "начну", "начнешь", "начнёшь", "начнет", "начнёт", "перестану", "продолжу",
        "попробую", "попробуешь", "попробует", "постараюсь", "успею", "забыл", "забыла",
        "надо", "нужно", "можно", "нельзя", "пора", "готов", "готова", "готовы",
        "должен", "должна", "должно", "должны", "рад", "рада", "рады",
        "хочется", "придется", "придётся", "стоит", "лучше", "нравится", "лень",
        "решил", "решила", "решило", "решили", "решу", "решишь", "решит", "решим", "решат",
        "пытался", "пыталась", "пытаюсь", "пытается", "старался", "старалась", "стараюсь", "старается",
        "собирался", "собиралась", "собираюсь", "собирается", "планирую", "планирует", "планировал", "планировала",
        "обещал", "обещала", "обещаю", "обещает", "успел", "успела", "успею", "успеет",
        "умею", "умеешь", "умеет", "умел", "умела", "люблю", "любишь", "любит", "любил", "любила",
        "привык", "привыкла", "учился", "училась", "просил", "просила", "предложил", "предложила",
        "боюсь", "боится", "боялся", "мечтаю", "мечтает", "мечтал"
    )

    internal val UK_INFINITIVE_TRIGGERS = setOf(
        "хочу", "хочеш", "хоче", "хочемо", "хочете", "хочуть", "хотів", "хотіла",
        "можу", "можеш", "може", "можемо", "можете", "можуть", "міг", "могла",
        "буду", "будеш", "буде", "будемо", "будете", "будуть",
        "треба", "потрібно", "можна", "варто", "пора", "готовий", "готова", "готові",
        "повинен", "повинна", "повинні", "хочеться", "доведеться", "подобається"
    )

    internal val RU_PREP_GENITIVE = setOf(
        "без", "для", "до", "из", "изо", "от", "ото", "у", "около", "возле",
        "после", "кроме", "ради", "против", "вместо", "среди", "вокруг", "мимо",
        "нет", "нету", "много", "мало", "сколько", "несколько"
    )
    internal val RU_PREP_DATIVE = setOf("к", "ко", "по", "благодаря", "вопреки", "навстречу")
    internal val RU_PREP_INSTRUMENTAL = setOf(
        "с", "со", "под", "подо", "над", "надо", "перед", "передо", "между", "рядом"
    )
    internal val RU_PREP_PREPOSITIONAL = setOf("о", "об", "обо", "при")
    internal val RU_PREP_LOC_ACC = setOf("в", "во", "на", "за")
    internal val RU_PREP_ACC = setOf("про", "через", "сквозь")

    internal val UK_PREP_GENITIVE = setOf(
        "без", "для", "до", "з", "із", "від", "біля", "після", "крім", "окрім",
        "проти", "замість", "серед", "навколо", "нема", "немає", "багато", "мало"
    )
    internal val UK_PREP_DATIVE = setOf("завдяки", "всупереч", "назустріч")
    internal val UK_PREP_INSTRUMENTAL = setOf("під", "над", "перед", "між", "поруч", "разом")
    internal val UK_PREP_LOC = setOf("в", "у", "на", "по", "при", "о", "об")

    internal val RU_1SG_ENDINGS = arrayOf("юсь", "усь", "ю", "у")
    internal val RU_1SG_IRREG = setOf("ем", "дам", "буду", "могу", "хочу", "бегу", "иду", "еду")
    internal val RU_2SG_ENDINGS = arrayOf("ешься", "ёшься", "ишься", "ешь", "ёшь", "ишь")
    internal val RU_2SG_IRREG = setOf("ешь", "дашь")
    internal val RU_3SG_ENDINGS = arrayOf("ется", "ётся", "ится", "ет", "ёт", "ит")
    internal val RU_1PL_ENDINGS = arrayOf("емся", "ёмся", "имся", "ем", "ём", "им")
    internal val RU_2PL_ENDINGS = arrayOf("етесь", "ётесь", "итесь", "ете", "ёте", "ите")
    internal val RU_3PL_ENDINGS = arrayOf("утся", "ются", "атся", "ятся", "ут", "ют", "ат", "ят")
    internal val RU_INF_ENDINGS = arrayOf("ться", "тись", "чься", "ть", "ти", "чь")
    internal val RU_PAST_M = arrayOf("лся", "л")
    internal val RU_PAST_F = arrayOf("лась", "ла")
    internal val RU_PAST_N = arrayOf("лось", "ло")
    internal val RU_PAST_P = arrayOf("лись", "ли")


    internal val HOISTED_SET_1 = setOf("мне", "тебе", "нём", "нем", "ней", "нас", "вас", "них", "себе", "чём", "чем", "ком", "этом", "этой", "том", "той")
    internal val HOISTED_SET_2 = setOf("этом", "этой", "эту", "это", "ней", "нём", "нем", "них", "нас", "вас", "неё", "нее", "него", "себе", "себя")
    internal val HOISTED_SET_3 = setOf("меня", "тебя", "него", "неё", "нее", "нас", "вас", "них", "себя", "этого", "этой", "того", "той", "чего", "кого")
    internal val HOISTED_SET_4 = setOf("мне", "тебе", "нему", "ней", "нам", "вам", "ним", "себе", "этому", "этой", "тому", "той", "чему", "кому")
    internal val HOISTED_SET_5 = setOf("мной", "мною", "тобой", "тобою", "ним", "ней", "нами", "вами", "ними", "собой", "собою", "этим", "этой", "тем", "той", "кем", "чем")
    internal val HOISTED_SET_6 = setOf("меня", "тебя", "него", "неё", "нее", "нас", "вас", "них", "себя", "это", "эту", "того", "ту")
    internal val HOISTED_SET_7 = setOf("мені", "тобі", "ньому", "ній", "нас", "вас", "них", "собі", "цьому", "цій", "тому", "тій")
    internal val HOISTED_SET_8 = setOf("мене", "тебе", "нього", "неї", "нас", "вас", "них", "себе", "цього", "цієї", "того", "тієї")
    internal val HOISTED_SET_9 = setOf("мені", "тобі", "йому", "їй", "нам", "вам", "їм", "собі")
    internal val HOISTED_SET_10 = setOf("мною", "тобою", "ним", "нею", "нами", "вами", "ними", "собою")
    internal val HOISTED_SET_11 = setOf("not", "always", "never", "just", "really", "also", "already", "still")
    internal val HOISTED_SET_12 = setOf("para", "sin", "quiero", "puedo", "debo", "necesito", "voy")
    internal val HOISTED_SET_13 = setOf("no", "ya", "siempre", "nunca", "también", "solo", "aquí")
    internal val HOISTED_SET_14 = setOf("soy", "estoy", "tengo", "voy", "hago", "digo", "quiero", "puedo", "sé")
    internal val HOISTED_SET_15 = setOf("eres", "estás", "tienes", "vas", "haces", "quieres", "puedes")
    internal val HOISTED_SET_16 = setOf("es", "está", "tiene", "va", "hace", "quiere", "puede")
    internal val HOISTED_SET_17 = setOf("somos", "estamos", "tenemos", "vamos", "hacemos")
    internal val HOISTED_SET_18 = setOf("son", "están", "tienen", "van", "hacen", "quieren", "pueden")
    internal val HOISTED_SET_19 = setOf("pour", "sans", "veux", "peux", "dois", "faut", "vais")
    internal val HOISTED_SET_20 = setOf("ne", "n'", "toujours", "jamais", "déjà", "bien", "aussi")
    internal val HOISTED_SET_21 = setOf("suis", "ai", "vais", "fais", "veux", "peux", "dois", "sais")
    internal val HOISTED_SET_22 = setOf("es", "as", "vas", "fais", "veux", "peux", "dois")
    internal val HOISTED_SET_23 = setOf("est", "a", "va", "fait", "veut", "peut", "doit", "faut")
    internal val HOISTED_SET_24 = setOf("sommes", "avons", "allons", "faisons")
    internal val HOISTED_SET_25 = setOf("êtes", "avez", "allez", "faites")
    internal val HOISTED_SET_26 = setOf("sont", "ont", "vont", "font", "veulent", "peuvent")
    internal val HOISTED_SET_27 = setOf("zu", "um", "ohne", "kann", "will", "muss", "soll", "möchte")
    internal val HOISTED_SET_28 = setOf("nicht", "immer", "nie", "schon", "auch", "noch", "gerne")
    internal val HOISTED_SET_29 = setOf("bin", "habe", "werde", "kann", "will", "muss", "möchte", "weiß")
    internal val HOISTED_SET_30 = setOf("bist", "hast", "wirst", "kannst", "willst", "musst", "möchtest")
    internal val HOISTED_SET_31 = setOf("ist", "hat", "wird", "kann", "will", "muss", "möchte")
    internal val HOISTED_SET_32 = setOf("sind", "haben", "werden", "können", "wollen", "müssen")
    internal val HOISTED_SET_33 = setOf("seid", "habt", "werdet", "könnt", "wollt", "müsst")
    internal val HOISTED_SET_34 = setOf("para", "sem", "quero", "posso", "devo", "vou")
    internal val HOISTED_SET_35 = setOf("não", "já", "sempre", "nunca", "também", "só")
    internal val HOISTED_SET_36 = setOf("sou", "estou", "tenho", "vou", "faço", "quero", "posso", "sei")
    internal val HOISTED_SET_37 = setOf("é", "está", "tem", "vai", "faz", "quer", "pode")
    internal val HOISTED_SET_38 = setOf("somos", "estamos", "temos", "vamos", "fazemos")
    internal val HOISTED_SET_39 = setOf("são", "estão", "têm", "vão", "fazem", "querem", "podem")
    internal val HOISTED_SET_40 = setOf("per", "senza", "voglio", "posso", "devo")
    internal val HOISTED_SET_41 = setOf("non", "già", "sempre", "mai", "anche", "solo")
    internal val HOISTED_SET_42 = setOf("sono", "ho", "vado", "faccio", "voglio", "posso", "devo", "so")
    internal val HOISTED_SET_43 = setOf("sei", "hai", "vai", "fai", "vuoi", "puoi", "devi")
    internal val HOISTED_SET_44 = setOf("è", "ha", "va", "fa", "vuole", "può", "deve")
    internal val HOISTED_SET_45 = setOf("siamo", "abbiamo", "andiamo", "facciamo")
    internal val HOISTED_SET_46 = setOf("siete", "avete", "andate", "fate")
    internal val HOISTED_SET_47 = setOf("sono", "hanno", "vanno", "fanno", "vogliono", "possono")

}
