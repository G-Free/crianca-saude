package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Child
import java.util.UUID

@Entity(tableName = "child_profiles")
data class ChildProfileEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val name: String,
  val dateOfBirth: String, // YYYY-MM-DD
  val bloodType: String,
  val allergies: String,
  val gender: String = "M",
  val filiation: String = "Teresa Paulo e Mateus Paulo",
  val birthTime: String = "08:30",
  val naturalness: String = "Luanda",
  val nationality: String = "Angolana",
  val residence: String = "Rangel, Luanda",
  val phone1: String = "+244 923 112 233",
  val phone2: String = "+244 912 445 566",
  val email: String = "familia.paulo@gmail.com",
  val healthCenter: String = "Clínica General Katondo",
  val createdAt: Long = System.currentTimeMillis()
)

fun ChildProfileEntity.toDomainChild(): Child {
  return Child(
    id = id,
    fullName = name,
    birthDate = dateOfBirth,
    bloodType = bloodType,
    allergies = allergies,
    gender = gender,
    emergencyContactName = filiation,
    emergencyContactPhone = phone1,
    secondaryContactName = "Pai (Encarregado)",
    secondaryContactPhone = phone2,
    healthCenter = healthCenter
  )
}

fun Child.toProfileEntity(): ChildProfileEntity {
  return ChildProfileEntity(
    id = id,
    name = fullName,
    dateOfBirth = birthDate,
    bloodType = bloodType,
    allergies = allergies,
    gender = gender,
    filiation = emergencyContactName,
    phone1 = emergencyContactPhone,
    phone2 = secondaryContactPhone,
    healthCenter = healthCenter
  )
}
