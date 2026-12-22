package com.serenetype.keyboard.data

internal val AppStrings.cdShift: String
    get() = pick("shift", "шифт", "шифт")

internal val AppStrings.cdBackspace: String
    get() = pick("backspace", "удалить символ", "видалити символ")

internal val AppStrings.cdLanguage: String
    get() = pick("language", "язык", "мова")

internal val AppStrings.cdEmoji: String
    get() = pick("emoji", "эмодзи", "емодзі")

internal val AppStrings.cdReturn: String
    get() = pick("return", "ввод", "ввід")

internal val AppStrings.cdClose: String
    get() = pick("close", "закрыть", "закрити")

internal val AppStrings.cdStopDictation: String
    get() = pick("stop dictation", "остановить диктовку", "зупинити диктування")

internal val AppStrings.cdKeyboard: String
    get() = pick("keyboard", "клавиатура", "клавіатура")

internal val AppStrings.cdDictate: String
    get() = pick("dictate", "диктовать", "диктувати")

internal val AppStrings.cdDeleteWord: String
    get() = pick("delete word", "удалить слово", "видалити слово")

internal val AppStrings.cdSearch: String
    get() = pick("search", "поиск", "пошук")
