package com.cakrawala.digitallibrary.data.remote.dto

data class FirebaseLoginRequest(
    val id_token: String,
    val existing_account_password: String? = null
)

data class AuthResponseData(
    val token: String,
    val user: UserDto
)

data class UserDto(
    val id: Int,
    val name: String,
    val email: String,
    val role: String? = "member",
    val avatar: String? = null
)
