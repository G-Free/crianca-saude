package com.example

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Child
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Date
import java.util.UUID

class ChildHealthRepositoryRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun createChild_authenticatedOwner_succeeds() = runBlocking {
    val uid = signInTestUser(ALICE_EMAIL)
    val childId = "child-${UUID.randomUUID()}"
    val docRef = firestore.collection("users").document(uid).collection("children").document(childId)

    val payload = hashMapOf(
      "id" to childId,
      "userId" to uid,
      "fullName" to "Kafuxi Paulo",
      "birthDate" to "2024-07-15",
      "gender" to "M",
      "bloodType" to "O+",
      "createdAt" to Date()
    )

    withTimeout(DEFAULT_TIMEOUT_MS) {
      docRef.set(payload).await()
    }

    val snapshot = withTimeout(DEFAULT_TIMEOUT_MS) {
      docRef.get().await()
    }

    assertTrue(snapshot.exists())
    assertEquals("Kafuxi Paulo", snapshot.getString("fullName"))
  }

  @Test
  fun getChild_crossUserAccess_failsWithPermissionDenied() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    val childId = "child-${UUID.randomUUID()}"
    val aliceDocRef = firestore.collection("users").document(aliceUid).collection("children").document(childId)

    withTimeout(DEFAULT_TIMEOUT_MS) {
      aliceDocRef.set(
        hashMapOf(
          "id" to childId,
          "userId" to aliceUid,
          "fullName" to "Alice Child",
          "birthDate" to "2024-07-15",
          "gender" to "F",
          "bloodType" to "A+",
          "createdAt" to Date()
        )
      ).await()
    }

    // Sign in as Bob
    val bobUid = signInTestUser(BOB_EMAIL)
    val docRefFromBob = firestore.collection("users").document(aliceUid).collection("children").document(childId)

    try {
      withTimeout(DEFAULT_TIMEOUT_MS) {
        docRefFromBob.get().await()
      }
      fail("Expected FirebaseFirestoreException PERMISSION_DENIED")
    } catch (e: FirebaseFirestoreException) {
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
    }
  }

  @Test
  fun queryChildren_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
    auth.signOut()
    val docRef = firestore.collection("users").document("any_user").collection("children")
    try {
      withTimeout(DEFAULT_TIMEOUT_MS) {
        docRef.get().await()
      }
      fail("Expected FirebaseFirestoreException PERMISSION_DENIED")
    } catch (e: FirebaseFirestoreException) {
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
    }
  }

  companion object {
    const val ALICE_EMAIL = "alice@criancasaude.ao"
    const val BOB_EMAIL = "bob@criancasaude.ao"
    const val DEFAULT_TIMEOUT_MS = 5000L
  }
}
