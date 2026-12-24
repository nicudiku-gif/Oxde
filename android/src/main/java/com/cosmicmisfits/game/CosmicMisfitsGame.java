package com.cosmicmisfits.game;

import com.badlogic.gdx.*;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.*;
import com.badlogic.gdx.graphics.g3d.utils.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.*;
import java.util.*;
import net.mgsx.gltf.loaders.gltf.GLTFLoader;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;
import net.mgsx.gltf.scene3d.scene.SceneManager;

public class CosmicMisfitsGame extends ApplicationAdapter {
 enum State { MENU, PLAY, PAUSE, SETTINGS, HEROES, SHOP, LEVELUP, GAMEOVER, VICTORY }
 static class Mob { Scene scene; Vector3 p=new Vector3(); float hp,speed,scale; boolean boss,phaseTwo=false,extractionBoss=false; float tellTimer=0,attackTimer=1.5f; Mob(Scene scene,float x,float z,float h,float s,boolean b,float scale){this.scene=scene;p.set(x,0,z);hp=h;speed=s;boss=b;this.scale=scale;} }
 static class Shot { Vector3 p=new Vector3(),v=new Vector3(); float life=2,damage=1,splash=0; int type=0; }
 static class Vfx { ModelInstance instance; Vector3 p=new Vector3(),v=new Vector3(); float life,maxLife,size; }
 static class DamageText { Vector3 p=new Vector3(),screen=new Vector3(); float life=0.8f; int amount; boolean critical; }
 static class Obstacle { Vector3 p=new Vector3(); float radius; Obstacle(float x,float z,float r){p.set(x,0,z);radius=r;} }
 ModelBatch batch; Environment env; PerspectiveCamera cam; ModelBuilder mb; SceneManager sceneManager; Music bgMusic; Sound[] weaponSounds=new Sound[6]; Sound hitSfx,deathSfx,uiClickSfx,uiConfirmSfx,levelUpSfx,victorySfx; SceneAsset heroAsset; Scene heroScene; SceneAsset[] enemyAssets; Array<SceneAsset> loadedAssets=new Array<>(); Array<Scene> sceneryScenes=new Array<>(); HashMap<String,SceneAsset> assetCache=new HashMap<>(); String heroAnimation=""; Model floor,rock,crystal,player,enemy,elite,boss,bullet,bulletFlame,bulletLaser,bulletRocket,bulletPlasma; ModelInstance ground,hero; SpriteBatch ui; BitmapFont font; ShapeRenderer shapes; State state=State.MENU,settingsReturn=State.MENU; Array<Mob> mobs=new Array<>(); Array<Shot> shots=new Array<>(); Array<Obstacle> obstacles=new Array<>(); Array<Vfx> effects=new Array<>(); Array<DamageText> damageTexts=new Array<>(); Vector3 playerPos=new Vector3(0,0,0); Random rng=new Random(7); float hp=100,xp=0,elapsed=0,spawn=0,fire=0,level=1,sensitivity=1,musicVol=.7f,sfxVol=.8f,damageMultiplier=1f,fireInterval=.23f; Preferences prefs; int kills=0,resources=0,wave=1,weaponType=0; boolean vibration=true; boolean bossSpawnedThisWave=false,extractionBossSpawned=false,extractionBossDefeated=false; int quality=2; int[] upgradeChoices={0,1,2}; int contractTarget=10,contractProgress=0,contractsCompleted=0,totalKills=0,heroIndex=0,weaponLevel=1; float maxHp=100f,heroMoveMultiplier=1f,heroDamageBonus=1f; String notice="SURVIVE. MINE. EXTRACT.",zoneName="CRASH SITE"; int zoneIndex=0; float joyX,joyY,vibrationCooldown=0,controlScale=1f,saveTimer=0; boolean dragging=false; int upgrades=0; long reward=0; int joystickPointer=-1,attackPointer=-1,dashPointer=-1; boolean attackHeld=false,attackPending=false; float playerVelocityX=0,playerVelocityZ=0,facingAngle=180f,dashTimer=0,dashCooldown=0,dashDirX=0,dashDirZ=0,cameraShake=0,stepDistance=0,walkPhase=0,weaponRecoil=0,heroHurtTimer=0;
 @Override public void create(){batch=new ModelBatch();mb=new ModelBuilder();ui=new SpriteBatch();font=new BitmapFont();shapes=new ShapeRenderer();prefs=Gdx.app.getPreferences("cosmic-misfits-save");resources=prefs.getInteger("totalResources",0);quality=prefs.getInteger("graphics",2);vibration=prefs.getBoolean("vibration",true);musicVol=prefs.getFloat("music",.7f);sfxVol=prefs.getFloat("sfx",.8f);sensitivity=prefs.getFloat("sensitivity",1f);controlScale=prefs.getFloat("controlScale",1f);totalKills=prefs.getInteger("totalKills",0);heroIndex=MathUtils.clamp(prefs.getInteger("heroIndex",0),0,3);applyHeroStats();env=new Environment();env.set(new ColorAttribute(ColorAttribute.AmbientLight, .48f,.52f,.68f,1));env.add(new DirectionalLight().set(.72f,.82f,1f, -1,-2,-.5f));env.add(new DirectionalLight().set(.18f,.72f,1f, 1,-.4f,.7f));cam=new PerspectiveCamera(55,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());cam.position.set(0,15,17);cam.lookAt(0,0,0);cam.near=.1f;cam.far=100;cam.update(); buildModels(); loadGltfModels(); loadAudio(); Gdx.input.setInputProcessor(new InputAdapter(){ public boolean touchDown(int x,int y,int pointer,int button){ return CosmicMisfitsGame.this.touchDown(x,y,pointer,button); } public boolean touchUp(int x,int y,int pointer,int button){ return CosmicMisfitsGame.this.touchUp(x,y,pointer,button); } public boolean touchDragged(int x,int y,int pointer){ return CosmicMisfitsGame.this.touchDragged(x,y,pointer); } }); startRun(); state=State.MENU; }
 Model mat(float w,float h,float d,Color c){return mb.createBox(w,h,d,new Material(ColorAttribute.createDiffuse(c), new BlendingAttribute()), VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);}
 void buildModels(){
 long attrs=VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal;
 Material floorMat=new Material(ColorAttribute.createDiffuse(new Color(.035f,.055f,.085f,1)));
 Material rockMat=new Material(ColorAttribute.createDiffuse(new Color(.12f,.16f,.22f,1)));
 Material crystalMat=new Material(ColorAttribute.createDiffuse(new Color(.12f,.78f,.95f,1)));
 Material heroMat=new Material(ColorAttribute.createDiffuse(new Color(.18f,.68f,.92f,1)));
 Material enemyMat=new Material(ColorAttribute.createDiffuse(new Color(.78f,.12f,.32f,1)));
 Material eliteMat=new Material(ColorAttribute.createDiffuse(new Color(.95f,.32f,.12f,1)));
 Material bossMat=new Material(ColorAttribute.createDiffuse(new Color(.48f,.12f,.78f,1)));
 Material shotMat=new Material(ColorAttribute.createDiffuse(new Color(.22f,1f,.92f,1)));
 floor=mb.createBox(36,.35f,36,floorMat,attrs);
 rock=mb.createSphere(2.4f,1.55f,2.1f,12,10,rockMat,attrs);
 crystal=mb.createCone(.9f,2.2f,.9f,6,crystalMat,attrs);
 player=mb.createCylinder(.82f,1.55f,.82f,12,heroMat,attrs);
 enemy=mb.createSphere(1.05f,1.15f,1.05f,12,9,enemyMat,attrs);
 elite=mb.createSphere(1.5f,1.75f,1.5f,14,10,eliteMat,attrs);
 boss=mb.createSphere(3.1f,3.25f,3.1f,18,14,bossMat,attrs);
 bullet=mb.createSphere(.28f,.28f,.28f,8,8,shotMat,attrs);
 Material flameMat=new Material(ColorAttribute.createDiffuse(new Color(1f,.32f,.06f,1)));
 Material laserMat=new Material(ColorAttribute.createDiffuse(new Color(.15f,.95f,1f,1)));
 Material rocketMat=new Material(ColorAttribute.createDiffuse(new Color(1f,.48f,.12f,1)));
 Material plasmaMat=new Material(ColorAttribute.createDiffuse(new Color(.68f,.24f,1f,1)));
 bulletFlame=mb.createSphere(.34f,.34f,.34f,8,8,flameMat,attrs);
 bulletLaser=mb.createSphere(.16f,.16f,.16f,8,8,laserMat,attrs);
 bulletRocket=mb.createSphere(.48f,.48f,.48f,8,8,rocketMat,attrs);
 bulletPlasma=mb.createSphere(.42f,.42f,.42f,10,10,plasmaMat,attrs);
 ground=new ModelInstance(floor);hero=new ModelInstance(player);
 
 for(int i=0;i<(quality==0?16:quality==1?25:34);i++){float a=rng.nextFloat()*6.283f,rad=5+rng.nextFloat()*12;float x=(float)Math.cos(a)*rad,z=(float)Math.sin(a)*rad;ModelInstance c=new ModelInstance(crystal);c.transform.setToTranslation(x,.95f,z).rotate(Vector3.Y,rng.nextFloat()*360).scale(.55f+rng.nextFloat()*.75f,.7f+rng.nextFloat()*.9f,.55f+rng.nextFloat()*.75f);crystals.add(c);}
 }
 Array<ModelInstance> rocks=new Array<>(),crystals=new Array<>();
 SceneAsset loadGltf(String path){SceneAsset asset=new GLTFLoader().load(Gdx.files.internal(path));loadedAssets.add(asset);return asset;}
 Scene addStatic(String path,float x,float y,float z,float scale,float rotation){SceneAsset asset=assetCache.get(path);if(asset==null){asset=loadGltf(path);assetCache.put(path,asset);}Scene scene=new Scene(asset.scene);scene.modelInstance.transform.setToTranslation(x,y,z).rotate(Vector3.Y,rotation).scale(scale,scale,scale);sceneManager.addScene(scene);sceneryScenes.add(scene);float radius=(path.contains("Building")||path.contains("House"))?1.45f*scale:(path.contains("Rock")?1.05f*scale:.72f*scale);obstacles.add(new Obstacle(x,z,radius));return scene;}
 void loadGltfModels(){
  sceneManager=new SceneManager(Gdx.graphics.isGL30Available()?48:24);sceneManager.setCamera(cam);sceneManager.setAmbientLight(.82f);
  DirectionalLightEx key=new DirectionalLightEx();key.direction.set(-1,-2,-.65f).nor();key.color.set(.78f,.88f,1f,1f);sceneManager.environment.add(key);
  DirectionalLightEx rim=new DirectionalLightEx();rim.direction.set(1,-.45f,.8f).nor();rim.color.set(.22f,.62f,1f,1f);sceneManager.environment.add(rim);
  heroAsset=loadGltf("models/space/Characters/GLTF/Astronaut_BarbaraTheBee.gltf");heroScene=new Scene(heroAsset.scene);heroScene.animationController.setAnimation("Idle_Gun",-1);heroAnimation="Idle_Gun";sceneManager.addScene(heroScene);
  enemyAssets=new SceneAsset[]{
   loadGltf("models/essentials/Enemy_QuadShell.gltf"),
   loadGltf("models/essentials/Enemy_EyeDrone.gltf"),
   loadGltf("models/essentials/Enemy_Trilobite.gltf")
  };
  buildZone(0);
 }
 void buildZone(int index){
  for(Scene old:sceneryScenes)sceneManager.removeScene(old);sceneryScenes.clear();obstacles.clear();zoneIndex=MathUtils.clamp(index,0,4);
  String[] names={"CRASH SITE","OVERGROWN JUNGLE","FROSTBITTEN MOON","LAVA WASTELAND","ABANDONED STATION"};zoneName=names[zoneIndex];
  Color[] floors={new Color(.035f,.055f,.085f,1),new Color(.045f,.095f,.055f,1),new Color(.48f,.62f,.72f,1),new Color(.19f,.055f,.035f,1),new Color(.055f,.065f,.09f,1)};
  ground.materials.get(0).set(ColorAttribute.createDiffuse(floors[zoneIndex]));
  float[][] ring={{-14,-15},{-7,-15},{0,-15},{7,-15},{14,-15},{-14,15},{-7,15},{0,15},{7,15},{14,15}};
  for(int i=0;i<ring.length;i++){String p=zoneIndex==1?"models/cubeworld/Tree_1.gltf":zoneIndex==2?"models/cubeworld/Block_Ice.gltf":zoneIndex==3?"models/cubeworld/DeadTree_1.gltf":zoneIndex==4?"models/space/Environment/GLTF/Rock_Large_1.gltf":"models/space/Environment/GLTF/Rock_Large_1.gltf";addStatic(p,ring[i][0],-.2f,ring[i][1],zoneIndex==2?1.2f:1.0f,(i*37)%360);}
  if(zoneIndex==0){
   for(int i=0;i<5;i++)addStatic("models/space/Environment/GLTF/Rock_1.gltf",-12+i*6,-.2f,-7+(i%2)*13,.8f+rng.nextFloat()*.45f,i*37);
   addStatic("models/space/Environment/GLTF/Building_L.gltf",-10,0,-11,.9f,35);addStatic("models/space/Environment/GLTF/House_Single.gltf",10,0,-11,1.1f,-35);addStatic("models/space/Environment/GLTF/MetalSupport.gltf",0,0,-14,1.1f,0);
   addStatic("models/essentials/Prop_Desk_Medium.gltf",-5,0,8,1.5f,25);addStatic("models/essentials/Prop_Locker.gltf",5,0,8,1.4f,-25);addStatic("models/essentials/Prop_SatelliteDish.gltf",0,0,12,1,0);addStatic("models/essentials/Prop_Barrel1.gltf",-8,0,-5,1.2f,35);addStatic("models/essentials/Prop_Chest.gltf",8,0,-5,1.2f,-35);addStatic("models/essentials/Prop_HealthPack.gltf",0,0,6,1,0);
  }else if(zoneIndex==1){
   String[] trees={"Tree_1","Tree_2","Tree_3","Bamboo","Bamboo_Mid"};for(int i=0;i<12;i++){float a=i*6.28318f/12f;addStatic("models/cubeworld/"+trees[i%trees.length]+".gltf",(float)Math.cos(a)*(7+i%3*2),0,(float)Math.sin(a)*(7+i%3*2),.8f+(i%3)*.18f,i*29);}
   for(int i=0;i<8;i++){float x=(i%4)*4-6,z=(i/4)*8-4;addStatic("models/cubeworld/Bush.gltf",x,0,z,.75f,i*45);addStatic("models/cubeworld/Mushroom.gltf",x+1.3f,0,z+1,.8f,0);}
  }else if(zoneIndex==2){
   String[] ice={"Block_Ice","Block_Snow","Crystal_Big","Crystal_Small","Block_Stone"};for(int i=0;i<16;i++){float a=i*6.28318f/16f;addStatic("models/cubeworld/"+ice[i%ice.length]+".gltf",(float)Math.cos(a)*(6+i%3*2),-.1f,(float)Math.sin(a)*(6+i%3*2),.9f+(i%3)*.2f,i*31);}
   for(int i=0;i<7;i++)addStatic("models/cubeworld/Block_Snow.gltf",-9+i*3,-.25f,(i%2==0)?-3:4,1.3f,0);
  }else if(zoneIndex==3){
   String[] lava={"DeadTree_1","Block_Coal","Block_Crystal","Rock1","Rock2"};for(int i=0;i<16;i++){float a=i*6.28318f/16f;addStatic("models/cubeworld/"+lava[i%lava.length]+".gltf",(float)Math.cos(a)*(6+i%3*2),-.1f,(float)Math.sin(a)*(6+i%3*2),.9f+(i%3)*.22f,i*41);}
   for(int i=0;i<8;i++)addStatic("models/cubeworld/Block_Coal.gltf",-9+i*2.5f,0,(i%2==0)?-4:4,1.2f,0);
  }else{
   addStatic("models/space/Environment/GLTF/Building_L.gltf",-10,0,-10,1.1f,45);addStatic("models/space/Environment/GLTF/House_Long.gltf",10,0,-10,1.1f,-45);addStatic("models/space/Environment/GLTF/GeodesicDome.gltf",0,0,10,1.25f,0);
   for(int i=0;i<8;i++){float a=i*6.28318f/8f;addStatic("models/essentials/Prop_Locker.gltf",(float)Math.cos(a)*7,0,(float)Math.sin(a)*7,1.15f,i*45);addStatic("models/essentials/Prop_Barrel1.gltf",(float)Math.cos(a)*10,0,(float)Math.sin(a)*10,.9f,i*45);}
   addStatic("models/essentials/Prop_SatelliteDish.gltf",0,0,-3,1.3f,0);addStatic("models/essentials/Prop_Chest.gltf",0,0,4,1.1f,0);
  }
 }
 void transitionZone(int direction){int next=zoneIndex+direction;if(next<0||next>4)return;for(Mob old:mobs)sceneManager.removeScene(old.scene);mobs.clear();shots.clear();buildZone(next);playerVelocityX=playerVelocityZ=0;cameraShake=.22f;Scene guardianScene=new Scene(enemyAssets[2].scene);guardianScene.animationController.setAnimation("Run",-1);sceneManager.addScene(guardianScene);mobs.add(new Mob(guardianScene,0,8,55f+zoneIndex*18f,.78f+zoneIndex*.08f,true,1.65f+zoneIndex*.12f));notice="ZONE GUARDIAN: "+zoneName;}
 void saveProgress(){if(state!=State.PLAY&&state!=State.PAUSE&&state!=State.SHOP&&!(state==State.SETTINGS&&settingsReturn==State.PAUSE))return;prefs.putBoolean("hasSave",true);prefs.putInteger("runContractTarget",contractTarget);prefs.putInteger("runContractProgress",contractProgress);prefs.putInteger("runContractsCompleted",contractsCompleted);prefs.putInteger("runWeaponLevel",weaponLevel);prefs.putFloat("runHp",hp);prefs.putFloat("runXp",xp);prefs.putFloat("runElapsed",elapsed);prefs.putFloat("runLevel",level);prefs.putInteger("runKills",kills);prefs.putInteger("runResources",resources);prefs.putInteger("runZone",zoneIndex);prefs.putInteger("runWeapon",weaponType);prefs.putBoolean("runBossSpawned",bossSpawnedThisWave);prefs.putBoolean("runExtractionSpawned",extractionBossSpawned);prefs.putBoolean("runExtractionDefeated",extractionBossDefeated);prefs.putInteger("runWave",wave);prefs.putFloat("runDamage",damageMultiplier);prefs.putFloat("runFireInterval",fireInterval);prefs.putFloat("runPlayerX",playerPos.x);prefs.putFloat("runPlayerZ",playerPos.z);prefs.flush();}
 void continueRun(){if(!prefs.getBoolean("hasSave",false))return;contractTarget=prefs.getInteger("runContractTarget",10);contractProgress=prefs.getInteger("runContractProgress",0);contractsCompleted=prefs.getInteger("runContractsCompleted",0);weaponLevel=prefs.getInteger("runWeaponLevel",1);for(Mob m:mobs)sceneManager.removeScene(m.scene);mobs.clear();shots.clear();hp=prefs.getFloat("runHp",100);xp=prefs.getFloat("runXp",0);elapsed=prefs.getFloat("runElapsed",0);level=prefs.getFloat("runLevel",1);kills=prefs.getInteger("runKills",0);resources=prefs.getInteger("runResources",0);weaponType=prefs.getInteger("runWeapon",0);bossSpawnedThisWave=prefs.getBoolean("runBossSpawned",false);extractionBossSpawned=prefs.getBoolean("runExtractionSpawned",false);extractionBossDefeated=prefs.getBoolean("runExtractionDefeated",false);wave=prefs.getInteger("runWave",1);damageMultiplier=prefs.getFloat("runDamage",1);fireInterval=prefs.getFloat("runFireInterval",.23f);playerPos.set(prefs.getFloat("runPlayerX",0),0,prefs.getFloat("runPlayerZ",0));buildZone(prefs.getInteger("runZone",0));if(extractionBossSpawned&&!extractionBossDefeated){Scene savedBoss=new Scene(enemyAssets[2].scene);savedBoss.animationController.setAnimation("Run",-1);sceneManager.addScene(savedBoss);Mob guardian=new Mob(savedBoss,playerPos.x+12,playerPos.z+12,140f,.9f,true,2.25f);guardian.extractionBoss=true;mobs.add(guardian);}else if(bossSpawnedThisWave){Scene savedBoss=new Scene(enemyAssets[2].scene);savedBoss.animationController.setAnimation("Run",-1);sceneManager.addScene(savedBoss);mobs.add(new Mob(savedBoss,playerPos.x+10,playerPos.z+10,65f+zoneIndex*16f,.8f, true,1.8f+zoneIndex*.1f));}spawn=0;fire=0;playerVelocityX=playerVelocityZ=0;attackHeld=false;attackPending=false;attackPointer=joystickPointer=dashPointer=-1;state=State.PLAY;notice="MISSION CONTINUED";}
 @Override public void pause(){saveProgress();}

 void applyHeroStats(){float[] hpValues={100f,135f,95f,90f};float[] speedValues={1f,.88f,1f,1.18f};float[] damageValues={1f,1.12f,1.25f,1.05f};maxHp=hpValues[MathUtils.clamp(heroIndex,0,3)];heroMoveMultiplier=speedValues[MathUtils.clamp(heroIndex,0,3)];heroDamageBonus=damageValues[MathUtils.clamp(heroIndex,0,3)];}
 String heroLabel(int i){String[] names={"BARBARA • SCOUT","BRUISER • HEAVY","TECH • ENGINEER","PHANTOM • ASSASSIN"};int[] unlock={0,25,60,100};String status=totalKills>=unlock[i]?(heroIndex==i?"SELECTED":"UNLOCKED"):(unlock[i]+" KILLS TO UNLOCK");return names[i]+" / "+status;}
 void generateUpgradeChoices(){int[] pool={0,1,2,3,4,5};for(int i=pool.length-1;i>0;i--){int j=rng.nextInt(i+1),t=pool[i];pool[i]=pool[j];pool[j]=t;}for(int i=0;i<3;i++)upgradeChoices[i]=pool[i];}
 String upgradeLabel(int id){switch(id){case 0:return "OVERCHARGE  +35% DAMAGE";case 1:return "RAPID FIRE  +25% RATE";case 2:return "WEAPON MASTERY  +18% DAMAGE";case 3:return "FIELD REPAIR  +35 HP";case 4:return "NEW WEAPON  "+new String[]{"ASSAULT RIFLE","SHOTGUN","FLAMETHROWER","LASER","ROCKET LAUNCHER","PLASMA CANNON"}[(weaponType+1)%6];default:return "ENERGY CELLS  +25% DASH CHARGE";}}
 void applyUpgrade(int id){if(id==0)damageMultiplier*=1.35f;else if(id==1)fireInterval=Math.max(.07f,fireInterval*.75f);else if(id==2)weaponLevel=Math.min(8,weaponLevel+1);else if(id==3)hp=Math.min(maxHp,hp+35);else if(id==4){weaponType=(weaponType+1)%6;notice="WEAPON EQUIPPED: "+new String[]{"ASSAULT RIFLE","SHOTGUN","FLAMETHROWER","LASER","ROCKET LAUNCHER","PLASMA CANNON"}[weaponType];}else{dashCooldown=Math.max(.35f,dashCooldown*.75f);notice="DASH SYSTEM UPGRADED";}}
 void loadAudio(){
  bgMusic=Gdx.audio.newMusic(Gdx.files.internal("audio/music.ogg"));bgMusic.setLooping(true);bgMusic.setVolume(musicVol);if(musicVol>0)bgMusic.play();
  weaponSounds[0]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/laserSmall_000.ogg"));
  weaponSounds[1]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/laserRetro_000.ogg"));
  weaponSounds[2]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/thrusterFire_000.ogg"));
  weaponSounds[3]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/laserLarge_000.ogg"));
  weaponSounds[4]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/explosionCrunch_000.ogg"));
  weaponSounds[5]=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/forceField_000.ogg"));
  hitSfx=Gdx.audio.newSound(Gdx.files.internal("audio/kenney/impactMetal_000.ogg"));
  deathSfx=Gdx.audio.newSound(Gdx.files.internal("audio/o-moba/death.ogg"));
  uiClickSfx=Gdx.audio.newSound(Gdx.files.internal("audio/o-moba/ui_click.ogg"));
  uiConfirmSfx=Gdx.audio.newSound(Gdx.files.internal("audio/o-moba/ui_confirm.ogg"));
  levelUpSfx=Gdx.audio.newSound(Gdx.files.internal("audio/o-moba/level_up.ogg"));
  victorySfx=Gdx.audio.newSound(Gdx.files.internal("audio/o-moba/victory.ogg"));
 }
 void playSfx(Sound sound){if(sound!=null&&sfxVol>.01f)sound.play(sfxVol);}
 void startRun(){prefs.putBoolean("hasSave",false);prefs.flush();applyHeroStats();hp=maxHp;contractTarget=10;contractProgress=0;contractsCompleted=0;weaponLevel=1;xp=0;elapsed=0;spawn=0;fire=0;level=1;kills=0;resources=0;damageMultiplier=heroDamageBonus;fireInterval=.23f;weaponType=0;wave=1;bossSpawnedThisWave=false;extractionBossSpawned=false;extractionBossDefeated=false;notice="SURVIVE. MINE. EXTRACT.";for(Mob m:mobs)sceneManager.removeScene(m.scene);mobs.clear();shots.clear();crystals.clear();for(int i=0;i<(quality==0?16:quality==1?25:34);i++){ModelInstance c=new ModelInstance(crystal);c.transform.setToTranslation(rng.nextFloat()*28-14,.8f,rng.nextFloat()*28-14);crystals.add(c);}playerPos.set(0,0,0);playerVelocityX=playerVelocityZ=0;facingAngle=180f;cameraShake=0;stepDistance=0;walkPhase=0;weaponRecoil=0;heroHurtTimer=0;effects.clear();damageTexts.clear();joystickPointer=-1;attackPointer=-1;dashPointer=-1;attackHeld=false;attackPending=false;dashTimer=0;dashCooldown=0;dashDirX=dashDirZ=0;joyX=joyY=0;dragging=false;vibrationCooldown=0;heroScene.modelInstance.transform.setToTranslation(0,.05f,0).rotate(Vector3.Y,facingAngle).scale(1.25f,1.25f,1.25f);if(!"Idle_Gun".equals(heroAnimation)){heroScene.animationController.setAnimation("Idle_Gun",-1);heroAnimation="Idle_Gun";}state=State.PLAY;}
 @Override public void render(){float dt=Math.min(Gdx.graphics.getDeltaTime(),.04f);if(state==State.PLAY)update(dt);Gdx.gl.glViewport(0,0,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());Gdx.gl.glClearColor(.012f,.018f,.038f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);float shakeX=cameraShake>0?MathUtils.random(-cameraShake,cameraShake):0f,shakeY=cameraShake>0?MathUtils.random(-cameraShake*.45f,cameraShake*.45f):0f;cam.position.set(playerPos.x+shakeX,15+shakeY,playerPos.z+17);cam.lookAt(playerPos.x,0,playerPos.z);cam.update();Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);batch.begin(cam);batch.render(ground,env);for(ModelInstance c:crystals)batch.render(c,env);for(Shot s:shots){Model shotModel=s.type==2?bulletFlame:s.type==3?bulletLaser:s.type==4?bulletRocket:s.type==5?bulletPlasma:bullet;ModelInstance b=new ModelInstance(shotModel);b.transform.setToTranslation(s.p.x,.8f,s.p.z);batch.render(b,env);}for(Vfx v:effects)batch.render(v.instance,env);batch.end();sceneManager.update(state==State.PLAY?dt:0f);sceneManager.render();drawUI();}
 void addEffect(float x,float y,float z,float vx,float vy,float vz,float life,float size,Model model){Vfx v=new Vfx();v.p.set(x,y,z);v.v.set(vx,vy,vz);v.life=v.maxLife=life;v.size=size;v.instance=new ModelInstance(model);v.instance.transform.setToTranslation(x,y,z).scale(size,size,size);effects.add(v);}
 void addDamageText(Mob mob,float damage){DamageText t=new DamageText();t.p.set(mob.p.x,mob.scale+1.05f,mob.p.z);t.amount=Math.max(1,Math.round(damage));t.critical=damage>=3.0f;t.life=.85f;damageTexts.add(t);}
 void updateEffects(float dt){for(int i=effects.size-1;i>=0;i--){Vfx v=effects.get(i);v.life-=dt;v.p.mulAdd(v.v,dt);v.v.y-=1.8f*dt;float k=Math.max(.08f,v.life/v.maxLife);v.instance.transform.setToTranslation(v.p).scale(v.size*(.55f+.65f*(1f-k)),v.size*(.55f+.65f*(1f-k)),v.size*(.55f+.65f*(1f-k)));if(v.life<=0)effects.removeIndex(i);}for(int i=damageTexts.size-1;i>=0;i--){DamageText t=damageTexts.get(i);t.life-=dt;t.p.y+=dt*1.15f;if(t.life<=0)damageTexts.removeIndex(i);}cameraShake=Math.max(0,cameraShake-dt*1.8f);}
 void addShot(Mob target,float spread,float speed,float damage,float life){Shot shot=new Shot();shot.p.set(playerPos.x,.8f,playerPos.z);shot.v.set(target.p.x-playerPos.x,0,target.p.z-playerPos.z).nor().rotate(Vector3.Y,spread).scl(speed);shot.damage=damage*damageMultiplier*(1f+(weaponLevel-1)*.18f);shot.life=life;shot.type=weaponType;shot.splash=weaponType==4?2.8f:0f;shots.add(shot);}
 void fireWeapon(Mob target){
  playSfx(weaponSounds[weaponType]);weaponRecoil=.14f;float aimRad=(facingAngle-180f)*MathUtils.degreesToRadians;addEffect(playerPos.x+(float)Math.sin(aimRad)*.95f,1.0f,playerPos.z+(float)Math.cos(aimRad)*.95f,0,.2f,0,.09f,.48f,bulletLaser);float[] intervals={.23f,.55f,.12f,.62f,1.05f,.42f};fire=Math.max(.07f,intervals[weaponType]*(fireInterval/.23f));
  if(weaponType==1){for(int i=-2;i<=2;i++)addShot(target,i*9f,13f,.58f,1.15f);}
  else if(weaponType==2){for(int i=-1;i<=1;i++)addShot(target,i*13f,8f,.72f,.62f);}
  else if(weaponType==3)addShot(target,0,38f,3.2f,1.1f);
  else if(weaponType==4)addShot(target,0,8.5f,6.5f,2.2f);
  else if(weaponType==5)addShot(target,0,12.5f,4.2f,1.5f);
  else addShot(target,0,17f,1.25f,2f);
 }
 void killMob(Mob mob){playSfx(deathSfx);for(int i=0;i<9;i++){float a=i*6.28318f/9f;addEffect(mob.p.x,.65f,mob.p.z,(float)Math.cos(a)*(1.4f+rng.nextFloat()),1.2f+rng.nextFloat()*1.8f,(float)Math.sin(a)*(1.4f+rng.nextFloat()),.38f+rng.nextFloat()*.22f,.34f,bulletPlasma);}cameraShake=Math.max(cameraShake,mob.boss?.34f:.12f);if(mob.extractionBoss){extractionBossDefeated=true;notice="EXTRACTION COMPLETE";playSfx(victorySfx);}sceneManager.removeScene(mob.scene);mobs.removeValue(mob,true);kills++;totalKills++;prefs.putInteger("totalKills",totalKills);xp+=1;resources+=mob.boss?20:1;contractProgress++;if(contractProgress>=contractTarget){contractsCompleted++;int contractReward=15+contractsCompleted*5;resources+=contractReward;prefs.putInteger("totalResources",prefs.getInteger("totalResources",0)+contractReward);contractProgress=0;contractTarget=Math.min(35,10+contractsCompleted*5);notice="CONTRACT COMPLETE  +"+contractReward+" MINERALS";}if(totalKills==25||totalKills==60||totalKills==100){notice=totalKills==25?"ACHIEVEMENT: VETERAN — BRUISER UNLOCKED":totalKills==60?"ACHIEVEMENT: TECH WHIZ — TECH UNLOCKED":"ACHIEVEMENT: SHADOW — PHANTOM UNLOCKED";prefs.flush();}prefs.putInteger("totalResources",prefs.getInteger("totalResources",0)+(mob.boss?20:1));prefs.flush();}
 void update(float dt){vibrationCooldown=Math.max(0,vibrationCooldown-dt);saveTimer+=dt;if(saveTimer>=8f){saveTimer=0;saveProgress();}weaponRecoil=Math.max(0,weaponRecoil-dt);heroHurtTimer=Math.max(0,heroHurtTimer-dt);walkPhase+=dt*(Math.abs(playerVelocityX)+Math.abs(playerVelocityZ))*.95f;elapsed+=dt;int currentWave=(int)(elapsed/25)+1;if(currentWave!=wave){wave=currentWave;bossSpawnedThisWave=false;}spawn+=dt;fire-=dt;if(elapsed>=180f&&!extractionBossSpawned){Scene finalBossScene=new Scene(enemyAssets[2].scene);finalBossScene.animationController.setAnimation("Run",-1);sceneManager.addScene(finalBossScene);Mob finalBoss=new Mob(finalBossScene,playerPos.x+12,playerPos.z+12,140f,.9f,true,2.25f);finalBoss.extractionBoss=true;mobs.add(finalBoss);extractionBossSpawned=true;notice="EXTRACTION GUARDIAN DEPLOYED";} if(spawn>Math.max(.22f,1.15f-wave*.06f)){spawn=0;int n=1+(int)(wave/3);for(int i=0;i<n;i++){float a=rng.nextFloat()*6.28f;float x=playerPos.x+(float)Math.cos(a)*13,z=playerPos.z+(float)Math.sin(a)*13;int type=wave>3&&rng.nextFloat()<.22f?2:rng.nextInt(2);Scene enemyScene=new Scene(enemyAssets[type].scene);String anim=type==1?"Idle":"Walk";enemyScene.animationController.setAnimation(anim,-1);sceneManager.addScene(enemyScene);mobs.add(new Mob(enemyScene,x,z,(type==2?8f:3f)*(1f+zoneIndex*.22f),(type==1?1.6f:2.0f)*(1f+zoneIndex*.07f),false,type==2?1.15f:1f));}if(elapsed>75&&wave>=5&&wave%5==0&&!bossSpawnedThisWave&&!extractionBossSpawned&&mobs.size<30){Scene bossScene=new Scene(enemyAssets[2].scene);bossScene.animationController.setAnimation("Run",-1);sceneManager.addScene(bossScene);mobs.add(new Mob(bossScene,playerPos.x+10,playerPos.z+10,65f+zoneIndex*16f,.8f+zoneIndex*.06f,true,1.8f+zoneIndex*.1f));bossSpawnedThisWave=true;}}
 float mx=0,my=0;if(joystickPointer>=0&&Gdx.input.isTouched(joystickPointer)){float x=Gdx.input.getX(joystickPointer),y=Gdx.graphics.getHeight()-Gdx.input.getY(joystickPointer);joyX=MathUtils.clamp((x-Gdx.graphics.getWidth()*.16f)/(Gdx.graphics.getWidth()*.13f*controlScale),-1,1);joyY=MathUtils.clamp((y-Gdx.graphics.getHeight()*.25f)/(Gdx.graphics.getHeight()*.13f*controlScale),-1,1);dragging=true;}else{joystickPointer=-1;dragging=false;joyX=joyY=0;}float inputLen=(float)Math.sqrt(joyX*joyX+joyY*joyY);float inputScale=inputLen>1f?1f/inputLen:1f;mx=joyX*inputScale*sensitivity;my=joyY*inputScale*sensitivity;dashCooldown=Math.max(0,dashCooldown-dt);dashTimer=Math.max(0,dashTimer-dt);float desiredX=mx*7f*heroMoveMultiplier,desiredZ=-my*7f*heroMoveMultiplier;if(dashTimer>0){desiredX=dashDirX*18f;desiredZ=dashDirZ*18f;cameraShake=Math.max(cameraShake,.055f);}float blend=1f-(float)Math.exp(-dt*(dashTimer>0?35f:(Math.abs(mx)+Math.abs(my)>.04f?18f:11f)));playerVelocityX=MathUtils.lerp(playerVelocityX,desiredX,blend);playerVelocityZ=MathUtils.lerp(playerVelocityZ,desiredZ,blend);float nextX=MathUtils.clamp(playerPos.x+playerVelocityX*dt,-16.2f,16.2f),nextZ=MathUtils.clamp(playerPos.z+playerVelocityZ*dt,-16.2f,16.2f);if(nextX==16.2f||nextX==-16.2f)playerVelocityX=0;if(nextZ==16.2f||nextZ==-16.2f)playerVelocityZ=0;if(nextX>15.1f&&zoneIndex<4){transitionZone(1);nextX=-15.1f;}else if(nextX< -15.1f&&zoneIndex>0){transitionZone(-1);nextX=15.1f;}for(Obstacle obstacle:obstacles){float ox=nextX-obstacle.p.x,oz=nextZ-obstacle.p.z,dist2=ox*ox+oz*oz,minDist=obstacle.radius+.58f;if(dist2<minDist*minDist){float dist=(float)Math.sqrt(Math.max(.0001f,dist2));float nx=ox/dist,nz=oz/dist;nextX=obstacle.p.x+nx*minDist;nextZ=obstacle.p.z+nz*minDist;if(Math.abs(playerVelocityX)>Math.abs(playerVelocityZ))playerVelocityX=0;else playerVelocityZ=0;}}nextX=MathUtils.clamp(nextX,-16.2f,16.2f);nextZ=MathUtils.clamp(nextZ,-16.2f,16.2f);float moved=Vector2.dst(playerPos.x,playerPos.z,nextX,nextZ);playerPos.set(nextX,0,nextZ);stepDistance+=moved;if(stepDistance>.95f&&moved>.001f){stepDistance=0;addEffect(playerPos.x,.12f,playerPos.z,.0f,.42f,.0f,.24f,.22f,bullet);}String nextHeroAnim=(Math.abs(playerVelocityX)+Math.abs(playerVelocityZ)>.35f)?"Run_Gun":"Idle_Gun";if(!nextHeroAnim.equals(heroAnimation)){heroScene.animationController.setAnimation(nextHeroAnim,-1);heroAnimation=nextHeroAnim;}
 Mob target=null;float best=Float.MAX_VALUE;for(Mob m:mobs){if(m.boss&&!m.phaseTwo&&m.hp<(m.scale>2f?70f:32.5f)){m.phaseTwo=true;m.speed*=1.65f;m.scale*=1.12f;m.scene.animationController.setAnimation("AttackAuto",-1);notice="BOSS PHASE II — ENRAGED";}Vector3 d=new Vector3(playerPos.x-m.p.x,0,playerPos.z-m.p.z);float len=d.len();if(len<best){best=len;target=m;}m.p.add((playerPos.x-m.p.x)/Math.max(1,len)*m.speed*dt,0,(playerPos.z-m.p.z)/Math.max(1,len)*m.speed*dt);m.scene.modelInstance.transform.setToTranslation(m.p.x,.0f,m.p.z).rotate(Vector3.Y,(float)Math.atan2(playerPos.x-m.p.x,playerPos.z-m.p.z)*MathUtils.radiansToDegrees+180f).scale(m.scale,m.scale,m.scale);if(m.boss){m.attackTimer-=dt;if(m.tellTimer>0){m.tellTimer-=dt;if(m.tellTimer<=0){float strikeDistance=Vector2.dst(playerPos.x,playerPos.z,m.p.x,m.p.z);if(strikeDistance<4.8f){hp-=24f;heroHurtTimer=.3f;cameraShake=Math.max(cameraShake,.32f);notice="BOSS STRIKE — EVADE THE NEXT WIND-UP";if(vibration)Gdx.input.vibrate(70);}}}else if(m.attackTimer<=0){m.tellTimer=.9f;m.attackTimer=4.4f;notice="BOSS WIND-UP — DASH AWAY!";for(int ring=0;ring<12;ring++){float a=ring*6.28318f/12f;addEffect(m.p.x+(float)Math.cos(a)*3.8f,.16f,m.p.z+(float)Math.sin(a)*3.8f,0,.18f,0,.9f,.28f,bulletFlame);}}}if(len<1.5f){hp-=dt*(m.boss?18:8);if(vibrationCooldown<=0){if(vibration)Gdx.input.vibrate(35);playSfx(hitSfx);vibrationCooldown=.35f;cameraShake=Math.max(cameraShake,.22f);heroHurtTimer=.24f;addEffect(playerPos.x,.35f,playerPos.z,0,.7f,0,.2f,.32f,bulletFlame);}}}
 if(target!=null&&(attackHeld||attackPending)){float dx=target.p.x-playerPos.x,dz=target.p.z-playerPos.z;if(dx*dx+dz*dz>.0001f)facingAngle=(float)Math.atan2(dx,dz)*MathUtils.radiansToDegrees+180f;}if(target!=null&&(attackPending||(attackHeld&&fire<=0))){fireWeapon(target);attackPending=false;}else if(target==null&&!attackHeld)attackPending=false;if(attackPointer>=0&&!Gdx.input.isTouched(attackPointer)){attackPointer=-1;attackHeld=false;}if(Math.abs(playerVelocityX)+Math.abs(playerVelocityZ)>.25f&&!attackHeld&&target==null)facingAngle=(float)Math.atan2(playerVelocityX,-playerVelocityZ)*MathUtils.radiansToDegrees+180f;float walkBob=(Math.abs(playerVelocityX)+Math.abs(playerVelocityZ)>.35f)?Math.abs((float)Math.sin(walkPhase*2.8f))*.075f:0f;float walkTilt=(Math.abs(playerVelocityX)+Math.abs(playerVelocityZ)>.35f)?(float)Math.sin(walkPhase*1.4f)*3.2f:0f;float hurtTilt=heroHurtTimer>0?(float)Math.sin((.24f-heroHurtTimer)*48f)*7f:0f;heroScene.modelInstance.transform.setToTranslation(playerPos.x,.05f+walkBob,playerPos.z).rotate(Vector3.Y,facingAngle).rotate(Vector3.Z,walkTilt+hurtTilt).rotate(Vector3.X,-weaponRecoil*95f).scale(1.25f,1.25f,1.25f);for(int i=shots.size-1;i>=0;i--){Shot s=shots.get(i);s.p.mulAdd(s.v,dt);s.life-=dt;boolean hit=false;for(int j=mobs.size-1;j>=0;j--){Mob m=mobs.get(j);if(Vector2.dst(s.p.x,s.p.z,m.p.x,m.p.z)<(m.boss?1.8f:.85f)){m.hp-=s.damage;hit=true;addDamageText(m,s.damage);addEffect(s.p.x,.75f,s.p.z,0,.8f,0,.18f,.3f,bulletLaser);if(m.hp<=0)killMob(m);if(s.splash>0){for(int k=mobs.size-1;k>=0;k--){Mob other=mobs.get(k);if(other!=m&&Vector2.dst(s.p.x,s.p.z,other.p.x,other.p.z)<s.splash){other.hp-=s.damage*.6f;addDamageText(other,s.damage*.6f);addEffect(other.p.x,.7f,other.p.z,0,.6f,0,.16f,.26f,bulletFlame);if(other.hp<=0)killMob(other);}}}break;}}if(hit||s.life<=0)shots.removeIndex(i);}updateEffects(dt);if(xp>=level*7&&!extractionBossDefeated){xp=0;level++;generateUpgradeChoices();state=State.LEVELUP;playSfx(levelUpSfx);}if(hp<=0){hp=0;reward=resources+kills/3;state=State.GAMEOVER;prefs.putBoolean("hasSave",false);prefs.flush();}else if(extractionBossDefeated){reward=resources+kills/3;state=State.VICTORY;prefs.putBoolean("hasSave",false);prefs.flush();} }
 void drawUI(){
  float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();
  ui.begin();
  if(state==State.MENU){
   ui.flush();ui.end();
   shapes.begin(ShapeRenderer.ShapeType.Filled);
   shapes.setColor(.012f,.025f,.05f,.82f);shapes.rect(w*.22f,h*.13f,w*.56f,h*.67f);
   shapes.end();
   shapes.begin(ShapeRenderer.ShapeType.Line);
   shapes.setColor(.08f,.72f,.92f,.95f);shapes.rect(w*.22f,h*.13f,w*.56f,h*.67f);
   shapes.end();
   ui.begin();
   center("COSMIC MISFITS",h*.72f,2.1f);
   center("ALIEN CAVE SURVIVAL",h*.62f,1.1f);
   button(prefs.getBoolean("hasSave",false)?"CONTINUE":"START MISSION",w*.5f,h*.49f);
   button("NEW MISSION",w*.5f,h*.40f);
   button("HEROES",w*.5f,h*.31f);
   button("SETTINGS",w*.5f,h*.22f);
  }else{
   Mob activeBoss=null;for(Mob m:mobs)if(m.extractionBoss){activeBoss=m;break;}else if(m.boss&&activeBoss==null)activeBoss=m;
   ui.flush();ui.end();
   float mapSize=92f,mapX=w-mapSize-18f,mapY=h-mapSize-156f;
   shapes.begin(ShapeRenderer.ShapeType.Filled);
   shapes.setColor(.012f,.025f,.05f,.88f);shapes.rect(14,h-112,350,96);
   shapes.setColor(.10f,.16f,.22f,1f);shapes.rect(26,h-48,220,12);
   shapes.setColor(.12f,.88f,.54f,1f);shapes.rect(26,h-48,220*MathUtils.clamp(hp/100f,0,1),12);
   shapes.setColor(.10f,.16f,.22f,1f);shapes.rect(26,22,w*.34f,8);
   shapes.setColor(.12f,.78f,.95f,1f);shapes.rect(26,22,w*.34f*MathUtils.clamp(xp/Math.max(1,level*7f),0,1),8);
   shapes.setColor(.025f,.07f,.11f,.78f);shapes.circle(w*.16f,h*.25f,52f*controlScale);
   shapes.setColor(.10f,.42f,.58f,.95f);shapes.circle(w*.16f+joyX*27f*controlScale,h*.25f+joyY*27f*controlScale,22f*controlScale);shapes.setColor(attackHeld?.12f:.08f,attackHeld?.88f:.72f,attackHeld?.62f:.92f,.9f);shapes.circle(w*.84f,h*.25f,43f*controlScale);shapes.setColor(.12f,.35f,.82f,.9f);shapes.circle(w*.84f,h*.45f,34f*controlScale);
   if(activeBoss!=null){shapes.setColor(.12f,.14f,.18f,1f);shapes.rect(w*.43f,h-138,w*.26f,10);shapes.setColor(.92f,.18f,.22f,1f);float maxBossHp=activeBoss.extractionBoss?140f:65f;shapes.rect(w*.43f,h-138,w*.26f*MathUtils.clamp(activeBoss.hp/maxBossHp,0,1),10);}
   shapes.setColor(.012f,.025f,.05f,.9f);shapes.rect(mapX,mapY,mapSize,mapSize);
   for(Mob m:mobs){float px=mapX+MathUtils.clamp((m.p.x+16.2f)/32.4f,0,1)*mapSize;float pz=mapY+MathUtils.clamp((m.p.z+16.2f)/32.4f,0,1)*mapSize;shapes.setColor(m.boss?1f:.92f,m.boss?.18f:.32f,m.boss?.18f:.42f,1f);shapes.circle(px,pz,m.boss?3.6f:2.1f);}
   shapes.setColor(.18f,1f,.72f,1f);shapes.circle(mapX+MathUtils.clamp((playerPos.x+16.2f)/32.4f,0,1)*mapSize,mapY+MathUtils.clamp((playerPos.z+16.2f)/32.4f,0,1)*mapSize,3.6f);
   shapes.end();
   shapes.begin(ShapeRenderer.ShapeType.Line);
   shapes.setColor(.08f,.62f,.82f,.9f);shapes.rect(14,h-112,350,96);shapes.rect(mapX,mapY,mapSize,mapSize);
   shapes.setColor(.08f,.62f,.82f,.85f);shapes.circle(w*.16f,h*.25f,52f*controlScale);shapes.setColor(.08f,.85f,.7f,.95f);shapes.circle(w*.84f,h*.25f,43f*controlScale);shapes.setColor(.25f,.55f,1f,.95f);shapes.circle(w*.84f,h*.45f,34f*controlScale);
   if(activeBoss!=null){shapes.setColor(.85f,.2f,.25f,1f);shapes.rect(w*.43f,h-138,w*.26f,10);}
   shapes.end();
   ui.begin();
   font.getData().setScale(1f);
   font.draw(ui,"VITALS",26,h-27);
   font.draw(ui,"HP  "+(int)hp+" / "+(int)maxHp",26,h-62);
   font.draw(ui,"LVL "+level+"   XP "+(int)xp+" / "+(level*7),26,h-88);
   font.draw(ui,zoneName,w*.43f,h-28);font.draw(ui,"OBJ: "+(activeBoss!=null?"DEFEAT BOSS":"SURVIVE"),w*.43f,h-46);font.draw(ui,"ELIMINATED  "+kills,w*.43f,h-64);
   font.draw(ui,"MINERALS  "+resources,w*.43f,h-82);font.draw(ui,"CONTRACT  ELIMINATE "+contractTarget+"  "+contractProgress+"/"+contractTarget,w*.43f,h-154);font.draw(ui,"WEAPON  "+new String[]{"ASSAULT RIFLE","SHOTGUN","FLAMETHROWER","LASER","ROCKET LAUNCHER","PLASMA CANNON"}[weaponType],w*.43f,h-100);font.draw(ui,notice,w*.43f,h-118);if(activeBoss!=null)font.draw(ui,activeBoss.extractionBoss?"EXTRACTION GUARDIAN":"ELITE BOSS",w*.43f,h-136);
   font.draw(ui,String.format("%02d:%02d",(int)elapsed/60,(int)elapsed%60),w*.83f,h-28);for(DamageText t:damageTexts){t.screen.set(t.p);cam.project(t.screen);font.getData().setScale(t.critical?1.25f:1f);font.setColor(t.critical?1f:.35f,t.critical?.55f:.9f,t.critical?.16f:1f,MathUtils.clamp(t.life/.22f,0,1));font.draw(ui,"-"+t.amount,t.screen.x,t.screen.y);}font.setColor(Color.WHITE);font.getData().setScale(1f);font.draw(ui,"FIRE",w*.84f-17f,h*.25f+5f);font.draw(ui,"DASH",w*.84f-18f,h*.45f+5f);if(elapsed<18f)font.draw(ui,"LEFT STICK: MOVE   HOLD FIRE: AUTO-AIM",w*.20f,h*.12f);
   button("Ⅱ",w-52,h-45);
   if(state==State.PAUSE)panel("PAUSED",new String[]{"RESUME","SETTINGS","RESTART","ARMORY","MAIN MENU"},h*.62f);
   if(state==State.SHOP)panel("FIELD ARMORY  •  MINERALS "+resources,new String[]{"MEDKIT  +45 HP  /  20","DAMAGE CORE  +15%  /  35","FIRE COIL  +12% RATE  /  35","BACK"},h*.62f);
   if(state==State.HEROES)panel("HERO ROSTER  •  TOTAL KILLS "+totalKills,new String[]{heroLabel(0),heroLabel(1),heroLabel(2),heroLabel(3),"BACK"},h*.66f);
   if(state==State.SETTINGS)panel("SETTINGS",new String[]{"MUSIC VOLUME  "+(int)(musicVol*100),"SFX VOLUME  "+(int)(sfxVol*100),"GRAPHICS  "+new String[]{"LOW","MEDIUM","HIGH"}[quality],"VIBRATION  "+(vibration?"ON":"OFF"),"SENSITIVITY  "+String.format("%.1f",sensitivity),"CONTROL SIZE  "+(int)(controlScale*100)+"%","BACK"},h*.68f);
   if(state==State.LEVELUP)panel("LEVEL UP — PICK 1 OF 3",new String[]{upgradeLabel(upgradeChoices[0]),upgradeLabel(upgradeChoices[1]),upgradeLabel(upgradeChoices[2])},h*.57f);
   if(state==State.GAMEOVER)panel("MISSION FAILED",new String[]{"SURVIVAL  "+(int)elapsed+" SEC","ENEMIES DEFEATED  "+kills,"LEVEL REACHED  "+level,"RESOURCES  "+resources,"REWARDS  "+reward,"RESTART","MAIN MENU"},h*.72f);
   if(state==State.VICTORY)panel("EXTRACTION COMPLETE",new String[]{"RESTART","MAIN MENU"},h*.6f);
  }
  ui.end();
 }
 void center(String s,float y,float scale){font.getData().setScale(scale);GlyphLayout layout=new GlyphLayout(font,s);font.draw(ui,s,(Gdx.graphics.getWidth()-layout.width)/2f,y);font.getData().setScale(1);}
 void button(String s,float x,float y){
  float w=Gdx.graphics.getWidth(),scale=Math.max(1f,w/1000f),bw=s.length()<=2?58f*scale:Math.min(w*.62f,Math.max(170f,(s.length()*9f+52f)*scale)),bh=36f*scale;
  ui.flush();ui.end();
  shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.025f,.065f,.105f,.96f);shapes.rect(x-bw/2f,y-bh+5f,bw,bh);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.08f,.72f,.92f,.95f);shapes.rect(x-bw/2f,y-bh+5f,bw,bh);shapes.end();
  ui.begin();GlyphLayout layout=new GlyphLayout(font,s);font.draw(ui,s,x-layout.width/2f,y-5f);
 }
 void panel(String title,String[] lines,float y){
  float w=Gdx.graphics.getWidth(),panelW=w*.52f,panelH=lines.length*42f+82f,x=(w-panelW)/2f,bottom=y-panelH+35f;
  ui.flush();ui.end();
  shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.012f,.028f,.055f,.97f);shapes.rect(x,bottom,panelW,panelH);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.08f,.72f,.92f,1f);shapes.rect(x,bottom,panelW,panelH);shapes.end();
  ui.begin();font.getData().setScale(1.2f);GlyphLayout layout=new GlyphLayout(font,title);font.draw(ui,title,(w-layout.width)/2f,y+22f);font.getData().setScale(1f);
  for(int i=0;i<lines.length;i++)button(lines[i],w*.5f,y-i*42f-20f);
 }
 public boolean touchDown(int x,int y,int p,int b){float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();float yy=h-y;if(state==State.PLAY){if(x>w-100&&yy>h-100){playSfx(uiClickSfx);state=State.PAUSE;saveProgress();return true;}if(x<w*.46f&&yy<h*.72f&&joystickPointer<0){joystickPointer=p;float px=x,py=yy;joyX=MathUtils.clamp((px-w*.16f)/(w*.13f*controlScale),-1,1);joyY=MathUtils.clamp((py-h*.25f)/(h*.13f*controlScale),-1,1);dragging=true;return true;}if(x>w*.68f&&yy>=h*.36f&&yy<h*.55f&&dashPointer<0){dashPointer=p;if(dashCooldown<=0){float dx=joyX, dz=-joyY;if(Math.abs(dx)+Math.abs(dz)<.1f){dx=(float)Math.sin((facingAngle-180f)*MathUtils.degreesToRadians);dz=(float)Math.cos((facingAngle-180f)*MathUtils.degreesToRadians);}float len=(float)Math.sqrt(dx*dx+dz*dz);if(len<.001f){dx=0;dz=1;len=1;}dashDirX=dx/len;dashDirZ=dz/len;dashTimer=.18f;dashCooldown=1.1f;playerVelocityX=dashDirX*18f;playerVelocityZ=dashDirZ*18f;}return true;}if(x>w*.64f&&yy<h*.34f&&attackPointer<0){attackPointer=p;attackHeld=true;attackPending=true;return true;}return true;}playSfx(uiClickSfx);if(state==State.MENU){if(yy>h*.44f&&yy<h*.54f){if(prefs.getBoolean("hasSave",false))continueRun();else startRun();}else if(yy>h*.35f&&yy<h*.43f)startRun();else if(yy>h*.26f&&yy<h*.34f)state=State.HEROES;else if(yy>h*.17f&&yy<h*.25f){settingsReturn=State.MENU;state=State.SETTINGS;}}else if(state==State.PLAY&&x>w-100&&yy>h-100)state=State.PAUSE;else if(state==State.PAUSE){int i=Math.round((h*.62f-33f-yy)/42f);if(i==0){state=State.PLAY;saveProgress();}else if(i==1){settingsReturn=State.PAUSE;state=State.SETTINGS;}else if(i==2)startRun();else if(i==3)state=State.SHOP;else if(i==4)state=State.MENU;}else if(state==State.SHOP){int i=Math.round((h*.62f-33f-yy)/42f);if(i==0){if(resources>=20&&hp<maxHp){resources-=20;hp=Math.min(maxHp,hp+45);notice="MEDKIT USED";}else notice="NEED 20 MINERALS OR HP IS FULL";}else if(i==1){if(resources>=35){resources-=35;damageMultiplier*=1.15f;notice="DAMAGE CORE INSTALLED";}else notice="NOT ENOUGH MINERALS";}else if(i==2){if(resources>=35){resources-=35;fireInterval=Math.max(.07f,fireInterval*.88f);notice="FIRE COIL INSTALLED";}else notice="NOT ENOUGH MINERALS";}else{state=State.PAUSE;saveProgress();}}else if(state==State.HEROES){int i=Math.round((h*.66f-33f-yy)/42f);if(i==4)state=State.MENU;else if(i>=0&&i<4){int required=new int[]{0,25,60,100}[i];if(totalKills>=required){heroIndex=i;applyHeroStats();prefs.putInteger("heroIndex",heroIndex);prefs.flush();notice=new String[]{"SCOUT SELECTED","BRUISER SELECTED","TECH SELECTED","PHANTOM SELECTED"}[i];}else notice="UNLOCK AT "+required+" TOTAL ELIMINATIONS";}}else if(state==State.SETTINGS){int i=Math.round((h*.68f-33f-yy)/42f);if(i==0){musicVol=(musicVol+.1f)%1.1f;if(bgMusic!=null){bgMusic.setVolume(musicVol);if(musicVol>0&&!bgMusic.isPlaying())bgMusic.play();}}else if(i==1)sfxVol=(sfxVol+.1f)%1.1f;else if(i==2){quality=(quality+1)%3;notice="GRAPHICS PRESET SAVED — RESTART TO APPLY";}else if(i==3)vibration=!vibration;else if(i==4)sensitivity=sensitivity>=1.8f?.6f:sensitivity+.2f;else if(i==5)controlScale=controlScale>=1.2f?.8f:controlScale+.1f;else state=settingsReturn;prefs.putFloat("music",musicVol);prefs.putFloat("sfx",sfxVol);prefs.putInteger("graphics",quality);prefs.putBoolean("vibration",vibration);prefs.putFloat("sensitivity",sensitivity);prefs.putFloat("controlScale",controlScale);prefs.flush();}else if(state==State.LEVELUP){int i=Math.round((h*.57f-33f-yy)/42f);if(i>=0&&i<3)applyUpgrade(upgradeChoices[i]);playSfx(uiConfirmSfx);state=State.PLAY;saveProgress();}else if(state==State.GAMEOVER){int i=Math.round((h*.72f-33f-yy)/42f);if(i==5)startRun();else if(i==6)state=State.MENU;}else if(state==State.VICTORY){int i=Math.round((h*.6f-33f-yy)/42f);if(i==0)startRun();else if(i==1)state=State.MENU;}return true;}
 public boolean touchUp(int x,int y,int p,int b){if(p==joystickPointer){joystickPointer=-1;joyX=joyY=0;dragging=false;}if(p==attackPointer){attackPointer=-1;attackHeld=false;}if(p==dashPointer)dashPointer=-1;return true;}
 public boolean touchDragged(int x,int y,int p){return p==joystickPointer||p==attackPointer;}
 @Override public void dispose(){if(sceneManager!=null)sceneManager.dispose();if(bgMusic!=null)bgMusic.dispose();for(Sound sound:weaponSounds)if(sound!=null)sound.dispose();if(hitSfx!=null)hitSfx.dispose();if(deathSfx!=null)deathSfx.dispose();if(uiClickSfx!=null)uiClickSfx.dispose();if(uiConfirmSfx!=null)uiConfirmSfx.dispose();if(levelUpSfx!=null)levelUpSfx.dispose();if(victorySfx!=null)victorySfx.dispose();for(SceneAsset asset:loadedAssets)asset.dispose();batch.dispose();ui.dispose();font.dispose();shapes.dispose();floor.dispose();rock.dispose();crystal.dispose();player.dispose();enemy.dispose();elite.dispose();boss.dispose();bullet.dispose();bulletFlame.dispose();bulletLaser.dispose();bulletRocket.dispose();bulletPlasma.dispose();}
}
