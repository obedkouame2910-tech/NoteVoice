package com.notevoice
import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity:AppCompatActivity(){
 private lateinit var noteText:TextView
 private val receiver=object:BroadcastReceiver(){
  override fun onReceive(c:Context,i:Intent){
   noteText.text=i.getStringExtra("note")?:"—"
  }
 }
 override fun onCreate(s:Bundle?){
  super.onCreate(s)
  val layout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(48,80,48,48)}
  val title=TextView(this).apply{text="🎵 NoteVoice";textSize=32f}
  noteText=TextView(this).apply{text="Prêt";textSize=56f}
  val info=TextView(this).apply{text="Appuie sur Démarrer, puis verrouille ton téléphone. Chante : la note sera annoncée dans tes écouteurs et affichée dans la notification.";textSize=18f}
  val start=Button(this).apply{text="▶ DÉMARRER L'ÉCOUTE (écran verrouillé OK)";textSize=20f}
  val stop=Button(this).apply{text="⏹ ARRÊTER";textSize=20f}
  start.setOnClickListener{
   val perms=mutableListOf(Manifest.permission.RECORD_AUDIO)
   if(Build.VERSION.SDK_INT>=33)perms.add(Manifest.permission.POST_NOTIFICATIONS)
   if(perms.any{ContextCompat.checkSelfPermission(this,it)!=PackageManager.PERMISSION_GRANTED}){
    ActivityCompat.requestPermissions(this,perms.toTypedArray(),1)
   }else startService()
  }
  stop.setOnClickListener{stopService(Intent(this,PitchService::class.java));noteText.text="Arrêté"}
  layout.addView(title);layout.addView(noteText);layout.addView(info);layout.addView(start);layout.addView(stop)
  setContentView(layout)
 }
 private fun startService(){
  ContextCompat.startForegroundService(this,Intent(this,PitchService::class.java))
  noteText.text="Écoute active…"
 }
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){
  super.onRequestPermissionsResult(r,p,g)
  if(g.isNotEmpty()&&g.all{it==PackageManager.PERMISSION_GRANTED})startService()
  else Toast.makeText(this,"Micro refusé : autorise le micro dans les réglages",Toast.LENGTH_LONG).show()
 }
 override fun onResume(){super.onResume();registerReceiver(receiver,IntentFilter("com.notevoice.NOTE"),RECEIVER_NOT_EXPORTED)}
 override fun onPause(){super.onPause();try{unregisterReceiver(receiver)}catch(e:Exception){}}
}
