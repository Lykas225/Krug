package com.nexo.family.model

data class FamilyWordGameRoom(
    val id: String,
    val familyId: String,
    val createdBy: String,
    val gameType: String,
    val puzzleId: String,
    val puzzleJson: String,
    val stateJson: String,
    val status: String,
    val currentTurnUserId: String?,
    val createdAt: String,
    val updatedAt: String
)
