package com.voicetrust.ai.domain.usecase

import kotlinx.coroutines.flow.Flow

/**
 * Base contracts for domain use cases enforcing clean MVVM boundaries.
 */
interface SuspendUseCase<in Params, out Result> {
    suspend operator fun invoke(params: Params): Result
}

interface FlowUseCase<in Params, out Result> {
    operator fun invoke(params: Params): Flow<Result>
}
