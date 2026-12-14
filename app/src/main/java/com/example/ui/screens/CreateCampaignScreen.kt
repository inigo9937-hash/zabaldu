package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Campaign
import com.example.data.model.CauseCategory
import com.example.data.model.CoverPreset
import com.example.ui.components.ZeroFeeTransparencyCard

private data class CampaignStarterIdea(
    val chipLabel: String,
    val title: String,
    val summary: String,
    val story: String,
    val category: CauseCategory,
    val location: String,
    val coverPreset: CoverPreset,
    val goalEuros: String
)

private val starterIdeas = listOf(
    CampaignStarterIdea(
        chipLabel = "Despensa vecinal",
        title = "Despensa solidaria de barrio",
        summary = "Cestas semanales de fruta, verdura y alimentos básicos para 40 familias.",
        story = "Desde nuestra asociación vecinal coordinamos compras directas con productoras locales para repartir alimentos frescos cada semana sin intermediarios ni comisiones.",
        category = CauseCategory.COMUNIDAD,
        location = "Bilbao",
        coverPreset = CoverPreset.COMMUNITY,
        goalEuros = "1500"
    ),
    CampaignStarterIdea(
        chipLabel = "Apoyo médico",
        title = "Rehabilitación infantil accesible",
        summary = "Sesiones de fisioterapia y material adaptado para familias sin recursos.",
        story = "Cada euro recaudado financia sesiones de rehabilitación y ayudas técnicas para niñas y niños de nuestra comarca, con seguimiento transparente de facturas.",
        category = CauseCategory.SALUD,
        location = "Donostia",
        coverPreset = CoverPreset.HEALTH,
        goalEuros = "2400"
    ),
    CampaignStarterIdea(
        chipLabel = "Aula abierta",
        title = "Biblioteca y refuerzo escolar abierto",
        summary = "Material escolar, ordenadores reacondicionados y mentoría gratuita.",
        story = "Queremos habilitar un espacio de estudio luminoso con acceso libre a libros, conectividad y acompañamiento educativo por las tardes para jóvenes del distrito.",
        category = CauseCategory.EDUCACION,
        location = "Vitoria-Gasteiz",
        coverPreset = CoverPreset.EDUCATION,
        goalEuros = "1800"
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateCampaignScreen(
    existingCampaign: Campaign?,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmitCreate: (
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalEurosText: String
    ) -> Unit,
    onSubmitEdit: (
        campaignId: String,
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalEurosText: String
    ) -> Unit
) {
    val isEditing = existingCampaign != null
    if (isEditing) {
        BackHandler(onBack = onBack)
    }

    var title by remember(existingCampaign?.id) { mutableStateOf(existingCampaign?.title.orEmpty()) }
    var summary by remember(existingCampaign?.id) { mutableStateOf(existingCampaign?.summary.orEmpty()) }
    var story by remember(existingCampaign?.id) { mutableStateOf(existingCampaign?.story.orEmpty()) }
    var category by remember(existingCampaign?.id) {
        mutableStateOf(existingCampaign?.categoryEnum ?: CauseCategory.COMUNIDAD)
    }
    var location by remember(existingCampaign?.id) { mutableStateOf(existingCampaign?.location.orEmpty()) }
    var coverPreset by remember(existingCampaign?.id) {
        mutableStateOf(existingCampaign?.coverPresetEnum ?: CoverPreset.COMMUNITY)
    }
    var goalEuros by remember(existingCampaign?.id) {
        mutableStateOf(
            existingCampaign?.let { (it.goalCents / 100L).toString() } ?: "1000"
        )
    }
    var previewPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewPhotoUri = uri
        }
    }

    val isTitleValid = title.trim().length in 5..100
    val isSummaryValid = summary.trim().length in 10..200
    val isStoryValid = story.trim().length in 20..3000
    val isLocationValid = location.trim().length in 2..80
    val goalVal = goalEuros.replace(",", ".").toDoubleOrNull() ?: 0.0
    val isGoalValid = goalVal in 10.0..1_000_000.0
    val canSubmit = isTitleValid && isSummaryValid && isStoryValid && isLocationValid && isGoalValid && !isSubmitting

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isEditing) "Editar campaña" else "Lanzar nueva causa")
                },
                navigationIcon = {
                    if (isEditing) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ZeroFeeTransparencyCard()

                if (!isEditing) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Plantillas rápidas de ejemplo",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(starterIdeas) { idea ->
                                OutlinedButton(
                                    onClick = {
                                        title = idea.title
                                        summary = idea.summary
                                        story = idea.story
                                        category = idea.category
                                        location = idea.location
                                        coverPreset = idea.coverPreset
                                        goalEuros = idea.goalEuros
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(idea.chipLabel)
                                }
                            }
                        }
                    }
                }

                // Visual Cover Preview & Selector
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Imagen de portada",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.large)
                    ) {
                        if (previewPhotoUri != null) {
                            AsyncImage(
                                model = previewPhotoUri,
                                contentDescription = "Vista previa seleccionada",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = coverPreset.drawableRes),
                                contentDescription = coverPreset.labelEs,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ilustraciones solidarias o foto local",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Galería")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(CoverPreset.entries, key = { it.code }) { preset ->
                            val isSelected = coverPreset == preset && previewPhotoUri == null
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        previewPhotoUri = null
                                        coverPreset = preset
                                    }
                                    .padding(4.dp)
                            ) {
                                Box {
                                    Image(
                                        painter = painterResource(id = preset.drawableRes),
                                        contentDescription = preset.labelEs,
                                        modifier = Modifier
                                            .size(width = 104.dp, height = 68.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        3.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        contentScale = ContentScale.Crop
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.labelEs,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // Category Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Categoría de la causa",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CauseCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.labelEs) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Título de la campaña") },
                    placeholder = { Text("Ej. Despensa comunitaria de Santutxu") },
                    supportingText = { Text("${title.trim().length}/100 (mínimo 5)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("campaign_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { if (it.length <= 80) location = it },
                        label = { Text("Localidad / Barrio") },
                        placeholder = { Text("Ej. Bilbao") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("campaign_location_input")
                    )
                    OutlinedTextField(
                        value = goalEuros,
                        onValueChange = { goalEuros = it },
                        label = { Text("Meta (€)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("campaign_goal_input")
                    )
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 200) summary = it },
                    label = { Text("Resumen breve") },
                    placeholder = { Text("Qué se va a lograr con los fondos...") },
                    supportingText = { Text("${summary.trim().length}/200 (mínimo 10)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("campaign_summary_input")
                )

                OutlinedTextField(
                    value = story,
                    onValueChange = { if (it.length <= 3000) story = it },
                    label = { Text("Historia y destino transparente de los fondos") },
                    placeholder = { Text("Explica quién impulsa la causa y cómo se usará cada euro...") },
                    supportingText = { Text("${story.trim().length}/3000 (mínimo 20)") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("campaign_story_input")
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Comisión de Zabaldu por recaudación",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "0 € (0%)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = {
                        if (existingCampaign != null) {
                            onSubmitEdit(
                                existingCampaign.id,
                                title,
                                summary,
                                story,
                                category,
                                location,
                                coverPreset,
                                goalEuros
                            )
                        } else {
                            onSubmitCreate(
                                title,
                                summary,
                                story,
                                category,
                                location,
                                coverPreset,
                                goalEuros
                            )
                        }
                    },
                    enabled = canSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("submit_campaign_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (isEditing) "Guardar cambios" else "Publicar campaña (0% comisiones)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
