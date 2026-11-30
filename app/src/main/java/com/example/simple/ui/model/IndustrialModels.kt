package com.example.simple.ui.model

enum class IndustrialStatus {
    NEUTRAL,
    INFO,
    RUNNING,
    SUCCESS,
    WARNING,
    ALARM,
    OFFLINE
}

enum class PickupState {
    IDLE,
    READY,
    RUNNING,
    COMPLETED,
    ALARM
}

enum class WorkflowStepState {
    COMPLETE,
    CURRENT,
    UPCOMING
}

data class DrawingItem(
    val drawingNumber: String
)

data class RequiredPart(
    val index: Int,
    val sym: String,
    val partName: String,
    val quantity: Int
)

data class ProductionHistoryItem(
    val id: Int,
    val dateTime: String,
    val drawingNumber: String,
    val productName: String,
    val pickupCount: Int,
    val result: String,
    val operatorName: String,
    val note: String
)
