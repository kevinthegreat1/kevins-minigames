package com.kevinthegreat.kevinsminigames.utils

enum class ShopPurchaseResult(override val reason: String) : Result {
    SUCCESS("purchase successful"),
    NOT_IN_GAME("player is not in this minigame"),
    NOT_FOUND("shop or offer not found"),
    CANNOT_PURCHASE("offer cannot be purchased"),
    NOT_ENOUGH_ITEMS("not enough items"),
    NOT_ENOUGH_CURRENCY("not enough currency"),
    PURCHASE_FAILED("purchase failed"),
}
