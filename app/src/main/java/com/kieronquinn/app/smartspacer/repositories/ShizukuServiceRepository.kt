package com.kieronquinn.app.smartspacer.repositories

import android.content.Context
import com.kieronquinn.app.smartspacer.ISmartspacerShizukuService
import com.kieronquinn.app.smartspacer.ISmartspacerSuiService
import com.kieronquinn.app.smartspacer.repositories.ShizukuServiceRepository.ShizukuServiceResponse
import com.kieronquinn.app.smartspacer.service.SmartspacerShizukuService
import com.kieronquinn.app.smartspacer.service.SmartspacerSuiService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

interface ShizukuServiceRepository {

    sealed class ShizukuServiceResponse<T> {
        data class Success<T>(val result: T): ShizukuServiceResponse<T>()
        data class Failed<T>(val reason: FailureReason): ShizukuServiceResponse<T>()

        enum class FailureReason {
            /**
             *  Shizuku is not bound, likely the user has not started it since rebooting
             */
            NO_BINDER,

            /**
             *  Permission to access Shizuku has not been granted
             */
            PERMISSION_DENIED,

            /**
             *  The service is not immediately available (only used in [runWithServiceIfAvailable])
             */
            NOT_AVAILABLE
        }

        /**
         *  Unwraps a result into either its value or null if it failed
         */
        fun unwrap(): T? {
            return (this as? Success)?.result
        }
    }

    val isReady: StateFlow<Boolean>
    val shizukuService: StateFlow<ISmartspacerShizukuService?>
    val suiService: StateFlow<ISmartspacerSuiService?>

    suspend fun assertReady(): Boolean
    suspend fun <T> runWithService(block: suspend (ISmartspacerShizukuService) -> T): ShizukuServiceResponse<T>
    fun <T> runWithServiceIfAvailable(block: (ISmartspacerShizukuService) -> T): ShizukuServiceResponse<T>
    suspend fun <T> runWithSuiService(block: suspend (ISmartspacerSuiService) -> T): ShizukuServiceResponse<T>
    fun <T> runWithSuiServiceIfAvailable(block: (ISmartspacerSuiService) -> T): ShizukuServiceResponse<T>
    fun disconnect()

    suspend fun shouldShowVersionOutdatedDialog(): Boolean
    fun onIgnoreVersion()

}

class ShizukuServiceRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context,
    private val settingsRepository: SmartspacerSettingsRepository
): ShizukuServiceRepository {

    private val scope = MainScope()

    private val localShizukuService: ISmartspacerShizukuService by lazy {
        SmartspacerShizukuService()
    }

    private val localSuiService: ISmartspacerSuiService by lazy {
        SmartspacerSuiService()
    }

    override val shizukuService: StateFlow<ISmartspacerShizukuService?> by lazy {
        MutableStateFlow(localShizukuService)
    }

    override val suiService: StateFlow<ISmartspacerSuiService?> by lazy {
        MutableStateFlow(localSuiService)
    }

    override val isReady = flow {
        settingsRepository.enhancedMode.set(true)
        emit(true)
    }.stateIn(scope, SharingStarted.Eagerly, true)

    override suspend fun assertReady(): Boolean {
        return true
    }

    override suspend fun <T> runWithService(
        block: suspend (ISmartspacerShizukuService) -> T
    ): ShizukuServiceResponse<T> {
        return ShizukuServiceResponse.Success(block(localShizukuService))
    }

    override fun <T> runWithServiceIfAvailable(
        block: (ISmartspacerShizukuService) -> T
    ): ShizukuServiceResponse<T> {
        return ShizukuServiceResponse.Success(block(localShizukuService))
    }

    override suspend fun <T> runWithSuiService(
        block: suspend (ISmartspacerSuiService) -> T
    ): ShizukuServiceResponse<T> {
        return ShizukuServiceResponse.Success(block(localSuiService))
    }

    override fun <T> runWithSuiServiceIfAvailable(
        block: (ISmartspacerSuiService) -> T
    ): ShizukuServiceResponse<T> {
        return ShizukuServiceResponse.Success(block(localSuiService))
    }

    override fun disconnect() {
        // No-op: local in-process service.
    }

    override suspend fun shouldShowVersionOutdatedDialog(): Boolean {
        return false
    }

    override fun onIgnoreVersion() {
        // No-op: Shizuku is not used.
    }

}
