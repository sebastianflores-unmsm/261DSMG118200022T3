package com.example.firebase_dsm

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.example.firebase_dsm.ui.theme.FirebaseDSMTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GithubAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import android.app.Activity
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FirebaseDSMTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    HabitCalendarApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
private fun HabitCalendarApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val habits = remember { listOf("Ejercicio", "Agua", "Lectura") }
    val month = remember { YearMonth.now() }
    val dateFormatter = remember { DateTimeFormatter.ISO_LOCAL_DATE }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val habitState = remember { mutableStateMapOf<String, Boolean>() }
    val credentialManager = remember { CredentialManager.create(context) }

    fun signInWithGoogle() {
        scope.launch {
            try {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(context.getString(R.string.default_web_client_id))
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(context, request)
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
                val credential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                
                auth.signInWithCredential(credential).await()
                Toast.makeText(context, "Sesión iniciada con Google", Toast.LENGTH_SHORT).show()
            } catch (e: GetCredentialException) {
                Toast.makeText(context, "Error de credenciales: ${e.message}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error al iniciar sesión: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun loadHabits(date: LocalDate) {
        scope.launch {
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(context, "Usuario no autenticado", Toast.LENGTH_SHORT).show()
                return@launch
            }
            runCatching {
                firestore.collection("users")
                    .document(user.uid)
                    .collection("habitEntries")
                    .document(date.format(dateFormatter))
                    .get()
                    .await()
            }.onSuccess { snapshot ->
                habits.forEach { habit ->
                    habitState[habit] = snapshot.getBoolean(habit) ?: false
                }
            }.onFailure { e ->
                Toast.makeText(context, "Error al cargar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun signInWithGithub() {
        val provider = OAuthProvider.newBuilder("github.com")
        val activity = context as? Activity ?: return

        scope.launch {
            runCatching {
                val pendingResult = auth.pendingAuthResult
                if (pendingResult != null) {
                    pendingResult.await()
                } else {
                    auth.startActivityForSignInWithProvider(activity, provider.build()).await()
                }
            }.onSuccess {
                Toast.makeText(context, "Sesión iniciada con GitHub", Toast.LENGTH_SHORT).show()
                loadHabits(selectedDate)
            }.onFailure {
                Toast.makeText(context, "Error GitHub: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun persistHabits(date: LocalDate) {
        scope.launch {
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(context, "Usuario no autenticado", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val safeMap = habits.associateWith { habitState[it] == true }
            runCatching {
                firestore.collection("users")
                    .document(user.uid)
                    .collection("habitEntries")
                    .document(date.format(dateFormatter))
                    .set(safeMap)
                    .await()
            }.onSuccess {
                Toast.makeText(context, "Guardado exitoso", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "Error al guardar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = "Firebase logo",
                tint = Color(0xFFFFA000),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = "Calendario de Habitos Firebase",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Text(
            text = "Mes: ${month.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${month.year}",
            style = MaterialTheme.typography.titleMedium
        )
        CalendarMonthGrid(
            month = month,
            selectedDate = selectedDate,
            onDateSelected = { date ->
                selectedDate = date
                loadHabits(date)
            }
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Usuario: ${auth.currentUser?.email ?: auth.currentUser?.displayName ?: "Anónimo"}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { signInWithGoogle() }, modifier = Modifier.weight(1f)) {
                        androidx.compose.material3.Icon(Icons.Outlined.AccountCircle, null)
                        Text(" Google", maxLines = 1)
                    }
                    Button(onClick = { signInWithGithub() }, modifier = Modifier.weight(1f)) {
                        androidx.compose.material3.Icon(Icons.Outlined.AccountCircle, null) // Usando Icono genérico temporalmente
                        Text(" GitHub", maxLines = 1)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Habitos para ${selectedDate.format(dateFormatter)}", fontWeight = FontWeight.SemiBold)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(180.dp)) {
                    items(habits) { habit ->
                        HabitItem(
                            label = habit,
                            checked = habitState[habit] ?: false,
                            onToggle = { checked ->
                                habitState[habit] = checked
                            }
                        )
                    }
                }
                Button(onClick = { persistHabits(selectedDate) }) {
                    Text("Guardar en Firebase")
                }
            }
        }
    }
}

@Composable
private fun HabitItem(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .background(
                if (checked) Color(0xFFD0F0C0) else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Text(if (checked) "Hecho" else "Pendiente", fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CalendarMonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value % 7
    val totalCells = offset + month.lengthOfMonth()
    val rows = (totalCells + 6) / 7
    var currentDay = 1

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(7) { dayIndex ->
                    val cellIndex = it * 7 + dayIndex
                    if (cellIndex < offset || currentDay > month.lengthOfMonth()) {
                        Box(modifier = Modifier.weight(1f).height(40.dp))
                    } else {
                        val date = month.atDay(currentDay++)
                        val isSelected = date == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFFA000) else Color.LightGray,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onDateSelected(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = date.dayOfMonth.toString())
                        }
                    }
                }
            }
        }
    }
}