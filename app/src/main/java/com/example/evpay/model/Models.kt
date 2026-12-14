package com.example.evpay.model

import com.google.firebase.firestore.PropertyName

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val roomId: String = ""
)

data class Room(
    val roomId: String = "",
    val roomName: String = "",
    val inviteCode: String = "",
    val members: List<String> = emptyList()
)

data class Expense(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val category: String = "",
    val paidByUid: String = "",
    val paidByName: String = "",
    val splitType: String = "EQUAL",
    val timestamp: Long = System.currentTimeMillis()
)

data class ShoppingItem(
    val id: String = "",
    val title: String = "",
    val addedByName: String = "",
    @get:PropertyName("isBought")
    @set:PropertyName("isBought")
    var isBought: Boolean = false
)

data class Bill(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val dueDay: String = "",
    @get:PropertyName("isPaid")
    @set:PropertyName("isPaid")
    var isPaid: Boolean = false,
    val paidByName: String = ""
)