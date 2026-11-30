package com.example.droidmacro

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.droidmacro.data.*
import com.example.droidmacro.service.OverlayService
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val store by lazy { MacroStore(this) }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme { Home() } } }
    private fun accessibilityEnabled(): Boolean {
        val manager=getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        return manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { it.resolveInfo.serviceInfo.packageName==packageName && it.resolveInfo.serviceInfo.name.endsWith("MacroAccessibilityService") }
    }
    @Composable private fun Home() {
        val macros by store.macros.collectAsState(initial=emptyList()); val scope= rememberCoroutineScope()
        var edit by remember { mutableStateOf<Macro?>(null) }; var refresh by remember { mutableIntStateOf(0) }; val overlay=Settings.canDrawOverlays(this); val access=accessibilityEnabled()
        LaunchedEffect(Unit) { while(true) { kotlinx.coroutines.delay(900); refresh++ } }; val tick=refresh
        fun launchMacro(m:Macro) { if (Settings.canDrawOverlays(this) && accessibilityEnabled()) { val i=Intent(this,OverlayService::class.java).setAction(OverlayService.ACTION_START).putExtra(OverlayService.EXTRA_ID,m.id); ContextCompat.startForegroundService(this,i) } }
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("DroidMacro",style=MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(8.dp))
            PermissionCard("Display over other apps",overlay) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
            PermissionCard("Accessibility Service",access) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            Spacer(Modifier.height(12.dp)); Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text("Saved macros",style=MaterialTheme.typography.titleLarge); Button(onClick={ edit=Macro(UUID.randomUUID().toString(),"New macro",steps=listOf(TapAction(200,400))) }) { Text("New") } }
            LazyColumn { items(macros,key={it.id}) { m -> Card(Modifier.fillMaxWidth().padding(vertical=5.dp)) { Column(Modifier.padding(12.dp)) { Text(m.name,style=MaterialTheme.typography.titleMedium);Text("${m.steps.size} steps · ${if(m.infinite) "Infinite" else "${m.repeatCount} loops"} · ${m.startDelaySeconds}s start delay"); Row {
                Button(enabled=overlay&&access,onClick={launchMacro(m)}){Text("Play")}; Spacer(Modifier.width(6.dp)); OutlinedButton(onClick={edit=m}){Text("Edit")}; Spacer(Modifier.width(6.dp)); TextButton(onClick={scope.launch{store.delete(m.id)}}){Text("Delete")}
            } } } } }
        }
        if (edit!=null) MacroEditor(edit!!, onDismiss={edit=null}, onSave={scope.launch{store.save(it);edit=null}})
    }
    @Composable private fun PermissionCard(title:String,enabled:Boolean,onClick:()->Unit) { Card(Modifier.fillMaxWidth().padding(vertical=3.dp)) { Row(Modifier.padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween) { Column(Modifier.weight(1f)){Text(title);Text(if(enabled)"Enabled" else "Required",color=if(enabled)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)}; if(!enabled) Button(onClick=onClick){Text("Open settings")} } } }
    @Composable private fun MacroEditor(initial:Macro,onDismiss:()->Unit,onSave:(Macro)->Unit) {
        var name by remember(initial.id){mutableStateOf(initial.name)};var start by remember(initial.id){mutableStateOf(initial.startDelaySeconds.toString())};var count by remember(initial.id){mutableStateOf(initial.repeatCount.toString())};var infinite by remember(initial.id){mutableStateOf(initial.infinite)};var steps by remember(initial.id){mutableStateOf(initial.steps)}
        AlertDialog(onDismissRequest=onDismiss,title={Text("Edit macro")},text={ LazyColumn(Modifier.heightIn(max=560.dp)) {
            item { OutlinedTextField(name,{name=it},label={Text("Name")});NumericField("start-${initial.id}",start,{start=it},"Start delay (seconds)");Row { Checkbox(infinite,{infinite=it});Text("Infinite loop",Modifier.padding(top=12.dp)) };if(!infinite) NumericField("count-${initial.id}",count,{count=it},"Repeat count",keyboardType=KeyboardType.Number) }
            items(steps,key={it.id}) { s -> val index=steps.indexOfFirst{it.id==s.id}; Card(Modifier.fillMaxWidth().padding(vertical=4.dp)) { Column(Modifier.padding(8.dp)) { Text("Step ${index+1}"); Row { NumericField("${s.id}-x",s.x.toString(),{v->steps=steps.toMutableList().also{it[index]=s.copy(x=v.toIntOrNull()?:0)}},"X px",Modifier.weight(1f),KeyboardType.Number);NumericField("${s.id}-y",s.y.toString(),{v->steps=steps.toMutableList().also{it[index]=s.copy(y=v.toIntOrNull()?:0)}},"Y px",Modifier.weight(1f),KeyboardType.Number) };NumericField("${s.id}-delay",s.delayBeforeSeconds.toString(),{v->steps=steps.toMutableList().also{it[index]=s.copy(delayBeforeSeconds=v.toDoubleOrNull()?:0.0)}},"Delay before (s)");NumericField("${s.id}-duration",s.tapDurationMs.toString(),{v->steps=steps.toMutableList().also{it[index]=s.copy(tapDurationMs=v.toLongOrNull()?:50)}},"Tap duration (ms)",keyboardType=KeyboardType.Number); Row { OutlinedButton(onClick={ val p=getSharedPreferences("target",0); if(p.contains("x")) steps=steps.toMutableList().also{it[index]=s.copy(x=p.getInt("x",s.x),y=p.getInt("y",s.y))} }){Text("Use picked target")};TextButton(onClick={steps=steps.filterIndexed{ i,_->i!=index }}){Text("Remove")}; if(index>0) TextButton(onClick={steps=steps.toMutableList().also{list->val tmp=list[index];list[index]=list[index-1];list[index-1]=tmp}}){Text("↑") } } } }
            }
            item { Button(onClick={steps=steps+TapAction(200,400)}){Text("Add tap step")}; Button(onClick={ val i=Intent(this@MainActivity,OverlayService::class.java).setAction(OverlayService.ACTION_MARKERS);if(Settings.canDrawOverlays(this@MainActivity))ContextCompat.startForegroundService(this@MainActivity,i) }){Text("Open target picker") } }
        } },confirmButton={TextButton(onClick={onSave(initial.copy(name=name.ifBlank{"Untitled"},startDelaySeconds=start.toDoubleOrNull()?:0.0,repeatCount=count.toIntOrNull()?:1,infinite=infinite,steps=steps))}){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
    }
    @Composable private fun NumericField(key:String,value:String,onValueChange:(String)->Unit,label:String,modifier:Modifier=Modifier,keyboardType:KeyboardType=KeyboardType.Decimal) {
        var text by remember(key) { mutableStateOf(TextFieldValue(value)) }
        var hasFocused by remember(key) { mutableStateOf(false) }
        val interactionSource = remember(key) { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        LaunchedEffect(value) { if (!hasFocused) text=TextFieldValue(value) }
        LaunchedEffect(isFocused) { if(isFocused && !hasFocused) { hasFocused=true; text=TextFieldValue(""); onValueChange("") } }
        OutlinedTextField(value=text,onValueChange={text=it;onValueChange(it.text)},modifier=modifier,interactionSource=interactionSource,label={Text(label)},keyboardOptions=KeyboardOptions(keyboardType=keyboardType))
    }
}
