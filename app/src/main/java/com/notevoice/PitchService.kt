package com.notevoice
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.util.Locale
import kotlin.math.*

class PitchService:Service(),TextToSpeech.OnInitListener{
 private var running=false
 private var thread:Thread?=null
 private var tts:TextToSpeech?=null
 private var ttsReady=false
 private var lastSpoken=""
 private var candidate=""
 private var candidateCount=0
 private val names=arrayOf("DO","DO DIÈSE","RÉ","RÉ DIÈSE","MI","FA","FA DIÈSE","SOL","SOL DIÈSE","LA","LA DIÈSE","SI")
 private val spoken=arrayOf("Do","Do dièse","Ré","Ré dièse","Mi","Fa","Fa dièse","Sol","Sol dièse","La","La dièse","Si")

 override fun onCreate(){
  super.onCreate()
  tts=TextToSpeech(this,this)
  val ch=NotificationChannel("notevoice","Écoute des notes",NotificationManager.IMPORTANCE_LOW)
  getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
 }
 override fun onInit(status:Int){
  if(status==TextToSpeech.SUCCESS){
   val r=tts?.setLanguage(Locale.FRANCE)
   if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED)tts?.language=Locale.FRENCH
   ttsReady=true
  }
 }
 private fun notif(text:String):Notification{
  val pi=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
  return NotificationCompat.Builder(this,"notevoice")
   .setSmallIcon(android.R.drawable.ic_btn_speak_now)
   .setContentTitle("🎵 NoteVoice — écoute active")
   .setContentText(text).setOngoing(true).setContentIntent(pi)
   .setPriority(NotificationCompat.PRIORITY_LOW).build()
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  if(Build.VERSION.SDK_INT>=29)
   startForeground(1,notif("Chante une note…"),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
  else startForeground(1,notif("Chante une note…"))
  if(!running){running=true;thread=Thread{listen()};thread?.start()}
  return START_STICKY
 }
 private fun listen(){
  val rate=44100;val size=4096
  val minBuf=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
  val rec=AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,
   AudioFormat.ENCODING_PCM_16BIT,max(minBuf,size*2))
  val buf=ShortArray(size)
  try{
   rec.startRecording()
   while(running){
    val n=rec.read(buf,0,size)
    if(n<=0)continue
    var rms=0.0;for(i in 0 until n)rms+=buf[i].toDouble()*buf[i]
    rms=sqrt(rms/n)
    if(rms<500){candidate="";candidateCount=0;lastSpoken="";continue} // silence
    val freq=autocorrelate(buf,n,rate)
    if(freq<65||freq>1200)continue
    val midi=(69+12*log2(freq/440.0)).roundToInt()
    val idx=((midi%12)+12)%12
    val octave=midi/12-1
    val note=names[idx]
    // stabilité : même note 3 fois de suite (~280 ms)
    if(note==candidate)candidateCount++ else{candidate=note;candidateCount=1}
    if(candidateCount>=3&&note!=lastSpoken){
     lastSpoken=note
     val display="$note$octave  •  ${freq.roundToInt()} Hz"
     getSystemService(NotificationManager::class.java).notify(1,notif("NOTE : $display"))
     sendBroadcast(Intent("com.notevoice.NOTE").setPackage(packageName).putExtra("note",display))
     if(ttsReady)tts?.speak(spoken[idx],TextToSpeech.QUEUE_FLUSH,null,"note")
    }
   }
  }catch(e:Exception){}
  finally{try{rec.stop()}catch(e:Exception){};rec.release()}
 }
 private fun autocorrelate(buf:ShortArray,n:Int,rate:Int):Double{
  var bestLag=-1;var best=0.0
  val minLag=rate/1200;val maxLag=rate/65
  for(lag in minLag..min(maxLag,n/2)){
   var sum=0.0
   for(i in 0 until n-lag)sum+=buf[i].toDouble()*buf[i+lag]
   if(sum>best){best=sum;bestLag=lag}
  }
  if(bestLag<=0)return -1.0
  return rate.toDouble()/bestLag
 }
 override fun onDestroy(){
  running=false;tts?.stop();tts?.shutdown();super.onDestroy()
 }
 override fun onBind(i:Intent?):IBinder?=null
}
