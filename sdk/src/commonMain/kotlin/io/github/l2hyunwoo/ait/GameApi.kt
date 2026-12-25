package io.github.l2hyunwoo.ait

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.*

/** 게임 프로필·리더보드·게임 정보 overlay API다. */
public class GameApi internal constructor(
    private val client: AppsInTossClient,
) {
    /** [Capability.GAME_PROFILE]가 필요하다. */
    public suspend fun getUserProfile(): GameProfile {
        val result = client.call("gameProfile")
        return decode("game profile") {
            val obj = Json.parseToJsonElement(result).jsonObject
            when (val status = obj.string("statusCode")) {
                "SUCCESS" -> GameProfile.Found(obj.string("nickname"), obj.string("profileImageUri"))
                "PROFILE_NOT_FOUND" -> GameProfile.NotFound
                else -> GameProfile.Unknown(status)
            }
        }
    }

    /** [Capability.LEADERBOARD]가 필요하다. */
    public suspend fun setLeaderboardScore(score: Double): LeaderboardSubmitResult {
        require(score.isFinite()) { "Score must be finite" }
        val result = client.call("leaderboardSubmit", buildJsonObject { put("score", score.toString()) })
        return decode("leaderboard") {
            LeaderboardSubmitResult.entries.decodeOr(
                LeaderboardSubmitResult.UNKNOWN,
                Json.parseToJsonElement(result).jsonObject.string("statusCode"),
            )
        }
    }

    /** [Capability.LEADERBOARD]가 필요하다. */
    public suspend fun openLeaderboard() {
        client.call("leaderboardOpen")
    }

    /**
     * 게임 정보 overlay가 완전히 사라질 때마다 방출한다. 사라지기 전에 수집해야 하며, 놓친 이벤트는 다시 전달하지 않는다.
     * 스스로 완료되지 않는다. [Capability.GAME_INFO_OVERLAY]가 필요하다.
     */
    public fun subscribeInfoOverlayHidden(): Flow<Unit> = client.stream("gameInfoOverlayHidden").map { }
}

/** [GameApi.getUserProfile]의 결과다. */
public sealed interface GameProfile {
    /**
     * 게임 프로필이 있다.
     *
     * @property nickname 프로필 닉네임.
     * @property profileImageUri 프로필 이미지 URI.
     */
    @ConsistentCopyVisibility
    public data class Found internal constructor(
        val nickname: String,
        val profileImageUri: String,
    ) : GameProfile

    /** 게임 프로필이 없다(공식 `PROFILE_NOT_FOUND`). */
    public data object NotFound : GameProfile

    /**
     * 이 SDK가 모르는 공식 [statusCode]다. 공식 SDK가 새 상태를 추가하면 받을 수 있다.
     *
     * @property statusCode 공식 SDK가 보낸 상태 코드 원문.
     */
    @ConsistentCopyVisibility
    public data class Unknown internal constructor(
        val statusCode: String,
    ) : GameProfile
}

/** [GameApi.setLeaderboardScore]의 결과로, 공식 `statusCode` 값에 대응한다. */
public enum class LeaderboardSubmitResult {
    SUCCESS,
    LEADERBOARD_NOT_FOUND,
    PROFILE_NOT_FOUND,
    UNPARSABLE_SCORE,

    /** 이 SDK가 모르는 공식 값이다. 공식 SDK가 새 값을 추가하면 받을 수 있다. */
    UNKNOWN,
}
