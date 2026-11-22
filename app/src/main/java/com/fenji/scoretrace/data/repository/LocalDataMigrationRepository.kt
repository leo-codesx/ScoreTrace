package com.fenji.scoretrace.data.repository

import com.fenji.scoretrace.data.local.UserPreferences
import com.fenji.scoretrace.data.local.dao.ExamRecordDao
import com.fenji.scoretrace.data.local.dao.ScoreRecordDao
import com.fenji.scoretrace.data.local.dao.TargetSchoolDao
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** 尚未归属于当前账号的本机历史数据统计。 */
data class UnclaimedLocalData(
    val scoreRecords: Int = 0,
    val targetSchools: Int = 0,
    val examRecords: Int = 0,
) {
    val total: Int get() = scoreRecords + targetSchools + examRecords
}

/**
 * 本机历史数据 → 账号的绑定（迁移）。
 *
 * 强制登录版本上线后，老用户的成绩 / 目标 / 考试等数据仍带旧 userId（或为空）；
 * 换用户池后新账号的 userId 与它们都不相等，登录时询问是否把它们绑定到当前账号，
 * 否则这些数据会因账号隔离而在界面上不可见。
 */
interface LocalDataMigrationRepository {
    suspend fun countUnclaimed(): UnclaimedLocalData

    /** 把不属于当前账号的数据绑定到当前登录账号，返回受影响行数（未登录返回 0）。 */
    suspend fun claimToCurrentUser(): Int
}

@Singleton
class DefaultLocalDataMigrationRepository @Inject constructor(
    private val scoreRecordDao: ScoreRecordDao,
    private val targetSchoolDao: TargetSchoolDao,
    private val examRecordDao: ExamRecordDao,
    private val userPreferences: UserPreferences,
) : LocalDataMigrationRepository {

    override suspend fun countUnclaimed(): UnclaimedLocalData {
        val uid = userPreferences.authUserId.first() ?: return UnclaimedLocalData()
        return UnclaimedLocalData(
            scoreRecords = scoreRecordDao.countUnowned(uid),
            targetSchools = targetSchoolDao.countUnowned(uid),
            examRecords = examRecordDao.countUnowned(uid),
        )
    }

    override suspend fun claimToCurrentUser(): Int {
        val uid = userPreferences.authUserId.first() ?: return 0
        return scoreRecordDao.claimUnowned(uid) +
            targetSchoolDao.claimUnowned(uid) +
            examRecordDao.claimUnowned(uid)
    }
}
