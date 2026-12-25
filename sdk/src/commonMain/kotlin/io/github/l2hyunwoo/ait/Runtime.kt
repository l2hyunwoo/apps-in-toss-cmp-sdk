package io.github.l2hyunwoo.ait

/** client가 연결된 실행 호스트다. */
public enum class RuntimeHost {
    /** 토스 앱 안의 앱인토스 호스트다(공식 environment `toss`). */
    APPS_IN_TOSS,

    /** 앱인토스 sandbox 호스트다(공식 environment `sandbox`). */
    SANDBOX,

    /** 명시적으로 고른 mock bridge다. 토스 호스트 테스트가 아니다. */
    MOCK,

    /** 앱인토스 호스트가 아닌 일반 브라우저다. 모든 capability가 false이고 요청은 [ErrorCode.UNSUPPORTED]로 실패한다. */
    BROWSER,
}

/** 현재 호스트가 실행할 수 있는 기능 묶음이다. 각 API는 필요한 capability를 문서에 적는다. */
public enum class Capability {
    HOST_EVENTS,

    // auth
    TOSS_LOGIN,
    TOSS_LOGIN_INTEGRATION,
    TOSS_SIGN,

    // user
    USER_ID,
    USER_KEY_AUTH_CODE,
    CONSENTED_DATA,
    DECLARED_AGE_RANGE,

    // share
    SHARE,
    SHARE_LINK,

    // screen, navigationBar
    CLOSE,
    SCREEN_AWAKE,
    SECURE_SCREEN,
    IOS_SWIPE_BACK,
    ORIENTATION,
    SCREEN_BRIGHTNESS,
    NAVIGATION_BAR,
    NAVIGATION_BAR_ACCESSORY_BUTTON,

    // storage
    STORAGE,
    STORAGE_BATCH,

    // device
    HAPTIC,
    DEVICE_INFO,
    OPEN_URL,
    FOLDABLE_DISPLAY,
    HINGE_STATE,
    CODE_SCANNER,
    GYROSCOPE,
    GRAVITY,

    // media, contacts, location, permissions
    PHOTOS,
    ALBUM,
    CAMERA,
    CONTACTS,
    LOCATION,
    LOCATION_UPDATES,
    PERMISSIONS,

    // clipboard
    CLIPBOARD,

    // environment
    ENVIRONMENT_INFO,
    NETWORK_STATUS,
    SERVER_TIME,
    APP_UPDATE_DIALOG,
    APPS_IN_TOSS_GLOBALS,

    // game
    GAME_PROFILE,
    LEADERBOARD,
    GAME_INFO_OVERLAY,

    // ads
    FULL_SCREEN_AD,
    ADMOB,
    BANNER_AD,

    // iap, tossPay, transfer
    IAP,
    IAP_SUBSCRIPTION,
    TOSS_PAY,
    TOSS_PAY_SUBSCRIPTION,
    TRANSFER,

    // promotion, analytics, review, notification, file, migration
    PROMOTION_REWARD,
    ANALYTICS,
    REVIEW,
    NOTIFICATION_AGREEMENT,
    PDF_VIEWER,
    SAVE_FILE,
    ORIGIN_STORAGE_MIGRATION,
}
