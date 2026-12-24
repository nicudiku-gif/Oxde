package com.cosmicmisfits.game;

import com.badlogic.gdx.*;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.*;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.*;
import java.util.*;
import net.mgsx.gltf.loaders.glb.GLBLoader;
import net.mgsx.gltf.loaders.gltf.GLTFLoader;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;
import net.mgsx.gltf.scene3d.scene.SceneManager;

public class CosmicMisfitsGame extends ApplicationAdapter {
 enum State { MENU, HUB, MISSION, LOADOUT, PLAY, PAUSE, SETTINGS, LEVELUP, GAMEOVER, VICTORY }
 public interface InitializationListener { void onReady(); void onFailure(Throwable error); }
 static class Mob { Scene scene; Vector3 p=new Vector3(); float hp,speed,scale; boolean boss,phaseTwo=false,extractionBoss=false; Mob(Scene scene,float x,float z,float h,float s,boolean b,float scale){this.scene=scene;p.set(x,0,z);hp=h;speed=s;boss=b;this.scale=scale;} }
 static final String[] WEAPON_NAMES={"ASSAULT RIFLE","SHOTGUN","FLAMETHROWER","LASER","ROCKET LAUNCHER","PLASMA CANNON"};
 static final float[] WEAPON_INTERVALS={.23f,.55f,.12f,.62f,1.05f,.42f};
 static class Shot { Vector3 p=new Vector3(),v=new Vector3(); ModelInstance visual; float life=2,damage=1,splash=0; int type=0; }
 ModelBatch batch; Environment env; PerspectiveCamera cam; ModelBuilder mb; SceneManager sceneManager; Music bgMusic; Sound[] weaponSounds=new Sound[6]; Sound hitSfx,deathSfx,uiClickSfx,uiConfirmSfx,levelUpSfx,victorySfx; SceneAsset heroAsset; Scene heroScene; SceneAsset[] enemyAssets; Scene airlockLeft,airlockRight; Node airlockLeftHatch,airlockRightHatch; Quaternion airlockLeftClosed=new Quaternion(),airlockRightClosed=new Quaternion(); Array<SceneAsset> loadedAssets=new Array<>(); Array<Scene> sceneryScenes=new Array<>(); HashMap<String,SceneAsset> assetCache=new HashMap<>(); String heroAnimation=""; Model floor,crystal,bullet,bulletFlame,bulletLaser,bulletRocket,bulletPlasma; ModelInstance ground; SpriteBatch ui; BitmapFont font; ShapeRenderer shapes; GlyphLayout uiLayout; State state=State.MENU,settingsReturn=State.MENU; Array<Mob> mobs=new Array<>(); Array<Shot> shots=new Array<>(); Array<Rectangle> shipObstacles=new Array<>(); Vector3 playerPos=new Vector3(0,0,0); Random rng=new Random(7); float hp=100,xp=0,elapsed=0,spawn=0,fire=0,level=1,sensitivity=1,musicVol=.7f,sfxVol=.8f,damageMultiplier=1f,fireInterval=.23f; Preferences prefs; int kills=0,resources=0,wave=1,weaponType=0; boolean vibration=true; boolean bossSpawnedThisWave=false,extractionBossSpawned=false,extractionBossDefeated=false,airlockOpen=false; int quality=2; String notice="SURVIVE. MINE. EXTRACT."; float joyX,joyY,vibrationCooldown=0; boolean dragging=false; long reward=0; final InitializationListener initializationListener; boolean initializationComplete=false,initializationFailed=false,launchReadySent=false;

 public CosmicMisfitsGame(){this(null);}
 public CosmicMisfitsGame(InitializationListener listener){initializationListener=listener;}
 @Override public void create(){
  try{
   batch=new ModelBatch();mb=new ModelBuilder();ui=new SpriteBatch();font=new BitmapFont();shapes=new ShapeRenderer();uiLayout=new GlyphLayout();prefs=Gdx.app.getPreferences("cosmic-misfits-save");resources=prefs.getInteger("totalResources",0);quality=MathUtils.clamp(prefs.getInteger("graphics",2),0,2);weaponType=MathUtils.clamp(prefs.getInteger("weapon",0),0,5);vibration=prefs.getBoolean("vibration",true);musicVol=prefs.getFloat("music",.7f);sfxVol=prefs.getFloat("sfx",.8f);sensitivity=prefs.getFloat("sensitivity",1f);
   env=new Environment();env.set(new ColorAttribute(ColorAttribute.AmbientLight,.34f,.39f,.48f,1));env.add(new DirectionalLight().set(.62f,.72f,.86f,-1,-2,-.5f));env.add(new DirectionalLight().set(.12f,.36f,.62f,1,-.4f,.7f));
   cam=new PerspectiveCamera(55,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());cam.position.set(0,15,17);cam.lookAt(0,0,0);cam.near=.1f;cam.far=48f;cam.update();
   buildModels();loadGltfModels();buildShipInterior();loadAudio();
   Gdx.input.setInputProcessor(new InputAdapter(){public boolean touchDown(int x,int y,int pointer,int button){return CosmicMisfitsGame.this.touchDown(x,y,pointer,button);}});
   startHub();state=State.MENU;initializationComplete=true;
  }catch(RuntimeException|LinkageError error){
   initializationFailed=true;
   if(initializationListener!=null)Gdx.app.postRunnable(()->initializationListener.onFailure(error));
  }
 }
 Model mat(float w,float h,float d,Color c){return mb.createBox(w,h,d,new Material(ColorAttribute.createDiffuse(c), new BlendingAttribute()), VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);}
 void buildModels(){
 long attrs=VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal;
 Material floorMat=new Material(ColorAttribute.createDiffuse(new Color(.035f,.055f,.085f,1)));
 Material crystalMat=new Material(ColorAttribute.createDiffuse(new Color(.12f,.78f,.95f,1)));
 Material shotMat=new Material(ColorAttribute.createDiffuse(new Color(.22f,1f,.92f,1)));
 floor=mb.createBox(36,.35f,36,floorMat,attrs);
 crystal=mb.createCone(.9f,2.2f,.9f,6,crystalMat,attrs);
 bullet=mb.createSphere(.28f,.28f,.28f,8,8,shotMat,attrs);
 Material flameMat=new Material(ColorAttribute.createDiffuse(new Color(1f,.32f,.06f,1)));
 Material laserMat=new Material(ColorAttribute.createDiffuse(new Color(.15f,.95f,1f,1)));
 Material rocketMat=new Material(ColorAttribute.createDiffuse(new Color(1f,.48f,.12f,1)));
 Material plasmaMat=new Material(ColorAttribute.createDiffuse(new Color(.68f,.24f,1f,1)));
 bulletFlame=mb.createSphere(.34f,.34f,.34f,8,8,flameMat,attrs);
 bulletLaser=mb.createSphere(.16f,.16f,.16f,8,8,laserMat,attrs);
 bulletRocket=mb.createSphere(.48f,.48f,.48f,8,8,rocketMat,attrs);
 bulletPlasma=mb.createSphere(.42f,.42f,.42f,10,10,plasmaMat,attrs);
 ground=new ModelInstance(floor);
 
 }
  Array<ModelInstance> crystals=new Array<>();
 SceneAsset loadGltf(String path){FileHandle file=Gdx.files.internal(path);SceneAsset asset=path.toLowerCase(Locale.ROOT).endsWith(".glb")?new GLBLoader().load(file):new GLTFLoader().load(file);loadedAssets.add(asset);return asset;}
 Scene addStatic(String path,float x,float y,float z,float scale,float rotation){SceneAsset asset=assetCache.get(path);if(asset==null){asset=loadGltf(path);assetCache.put(path,asset);}Scene scene=new Scene(asset.scene);scene.modelInstance.transform.setToTranslation(x,y,z).rotate(Vector3.Y,rotation).scale(scale,scale,scale);sceneManager.addScene(scene);sceneryScenes.add(scene);return scene;}
 void loadGltfModels(){
  sceneManager=new SceneManager(Gdx.graphics.isGL30Available()?48:24);sceneManager.setCamera(cam);sceneManager.setAmbientLight(.46f);
  DirectionalLightEx key=new DirectionalLightEx();key.direction.set(-1,-2,-.65f).nor();key.color.set(.68f,.76f,.9f,1f);sceneManager.environment.add(key);
  DirectionalLightEx rim=new DirectionalLightEx();rim.direction.set(1,-.45f,.8f).nor();rim.color.set(.16f,.42f,.7f,1f);sceneManager.environment.add(rim);
  heroAsset=loadGltf("models/space/Characters/GLTF/Astronaut_BarbaraTheBee.gltf");heroScene=new Scene(heroAsset.scene);heroScene.animationController.setAnimation("Idle_Gun",-1);heroAnimation="Idle_Gun";sceneManager.addScene(heroScene);
  enemyAssets=new SceneAsset[]{
   loadGltf("models/essentials/Enemy_QuadShell.gltf"),
   loadGltf("models/essentials/Enemy_EyeDrone.gltf"),
   loadGltf("models/essentials/Enemy_Trilobite.gltf")
  };
 }
 void buildShipInterior(){
   for(Scene oldScene:sceneryScenes)sceneManager.removeScene(oldScene);
   sceneryScenes.clear();shipObstacles.clear();
   addStatic("models/ship/low-poly-spaceship.glb",0f,.08f,-5f,.68f,180f);
   if(quality>0)addStatic("models/ship/spaceship-corridor-straight.glb",-8.1f,0f,6.2f,.92f,90f);
   addStatic("models/ship/spaceship-bridge-console-light.glb",0f,0f,8f,.88f,0f);
   if(quality==0)addStatic("models/ship/spaceship-viewport-window-large.glb",0f,0f,-10.2f,1f,0f);
   else if(quality==1){addStatic("models/ship/spaceship-viewport-window-large.glb",-1.55f,0f,-10.2f,1f,0f);addStatic("models/ship/spaceship-viewport-window-large.glb",1.55f,0f,-10.2f,1f,0f);}
   else for(int x=-1;x<=1;x++)addStatic("models/ship/spaceship-viewport-window-large.glb",x*3.05f,0f,-10.2f,1f,0f);
   airlockLeft=addStatic("models/ship/spaceship-airlock-door.glb",-10.2f,0f,0f,1f,90f);
   airlockRight=addStatic("models/ship/spaceship-airlock-door.glb",10.2f,0f,0f,1f,-90f);
   airlockLeftHatch=findNode(airlockLeft.modelInstance.nodes,"spaceship-airlock-door_hatch");
   airlockRightHatch=findNode(airlockRight.modelInstance.nodes,"spaceship-airlock-door_hatch");
   if(airlockLeftHatch==null||airlockRightHatch==null)throw new IllegalStateException("Ship airlock hatch nodes are missing.");
   airlockLeftClosed.set(airlockLeftHatch.rotation);airlockRightClosed.set(airlockRightHatch.rotation);
   if(airlockOpen)applyAirlockPose(true);
   shipObstacles.add(new Rectangle(-4.9f,-8.8f,9.8f,7.6f));
   if(quality>0)shipObstacles.add(new Rectangle(-9.7f,4.1f,3.2f,4.2f));
   shipObstacles.add(new Rectangle(-1.6f,7.1f,3.2f,2f));
 }
  Node findNode(Iterable<Node> nodes,String id){for(Node node:nodes){if(id.equals(node.id))return node;Node nested=findNode(node.getChildren(),id);if(nested!=null)return nested;}return null;}
  void applyAirlockPose(boolean open){
   Quaternion delta=new Quaternion(Vector3.Y,open?-110f:0f);
   airlockLeftHatch.rotation.set(airlockLeftClosed).mul(delta);airlockRightHatch.rotation.set(airlockRightClosed).mul(delta);
   airlockLeft.modelInstance.calculateTransforms();airlockRight.modelInstance.calculateTransforms();
  }
  void setAirlockOpen(boolean open){
   airlockOpen=open;applyAirlockPose(open);
   notice=open?"AIRLOCK OPEN · DOCKING BRIDGE ACCESS ENABLED":"AIRLOCK SEALED · FLIGHT DECK SAFE";
   playSfx(uiConfirmSfx);
  }
 boolean blockedByShipConsole(float x,float z){
   float bound=state==State.HUB?(airlockOpen?13f:10.4f):15.2f;
   if(Math.abs(x)>bound||Math.abs(z)>bound)return true;
   if(state!=State.HUB)return false;
  for(Rectangle r:shipObstacles)if(x>r.x-.45f&&x<r.x+r.width+.45f&&z>r.y-.45f&&z<r.y+r.height+.45f)return true;
  return false;
 }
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
 void selectWeapon(int selected){weaponType=(selected+6)%6;if(prefs!=null){prefs.putInteger("weapon",weaponType);prefs.flush();}}
 void startHub(){
  for(Mob mob:mobs)sceneManager.removeScene(mob.scene);
  mobs.clear();shots.clear();crystals.clear();playerPos.set(6f,0,7f);joyX=joyY=0;dragging=false;notice="FLIGHT DECK SECURE · ALL SYSTEMS READY";
  heroScene.modelInstance.transform.setToTranslation(0,.05f,playerPos.z).rotate(Vector3.Y,180f).scale(1f,1f,1f);
  if(!"Idle_Gun".equals(heroAnimation)){heroScene.animationController.setAnimation("Idle_Gun",-1);heroAnimation="Idle_Gun";}
  state=State.HUB;
 }
 void returnToHub(){startHub();}
 void startRun(){
  hp=100;xp=0;elapsed=0;spawn=0;fire=0;level=1;kills=0;resources=0;damageMultiplier=1f;fireInterval=.23f;wave=1;bossSpawnedThisWave=false;extractionBossSpawned=false;extractionBossDefeated=false;notice="SURVIVE. MINE. EXTRACT.";
  for(Mob mob:mobs)sceneManager.removeScene(mob.scene);
  mobs.clear();shots.clear();crystals.clear();for(int i=0;i<(quality==0?16:quality==1?25:34);i++){ModelInstance c=new ModelInstance(crystal);c.transform.setToTranslation(rng.nextFloat()*28-14,.8f,rng.nextFloat()*28-14);crystals.add(c);}
  playerPos.set(0,0,0);vibrationCooldown=0;heroScene.modelInstance.transform.setToTranslation(0,.05f,0).rotate(Vector3.Y,180f).scale(1.25f,1.25f,1.25f);
  if(!"Idle_Gun".equals(heroAnimation)){heroScene.animationController.setAnimation("Idle_Gun",-1);heroAnimation="Idle_Gun";}
  state=State.PLAY;
 }
 void updateHub(float dt){
  float x=0,y=0;
  if(Gdx.input.isTouched()){
   float touchX=Gdx.input.getX(),touchY=Gdx.graphics.getHeight()-Gdx.input.getY();
   if(touchX<Gdx.graphics.getWidth()*.42f&&touchY<Gdx.graphics.getHeight()*.72f){dragging=true;joyX=MathUtils.clamp((touchX-Gdx.graphics.getWidth()*.16f)/(Gdx.graphics.getWidth()*.13f),-1,1);joyY=MathUtils.clamp((touchY-Gdx.graphics.getHeight()*.25f)/(Gdx.graphics.getHeight()*.13f),-1,1);}
   else{dragging=false;joyX=joyY=0;}
  }else{dragging=false;joyX=joyY=0;}
  x=joyX*sensitivity;y=joyY*sensitivity;
  float limit=airlockOpen?13f:10.2f;
  float nextX=MathUtils.clamp(playerPos.x+x*dt*5f,-limit,limit),nextZ=MathUtils.clamp(playerPos.z-y*dt*5f,-10.2f,10.2f);
  if(!blockedByShipConsole(nextX,playerPos.z))playerPos.x=nextX;
  if(!blockedByShipConsole(playerPos.x,nextZ))playerPos.z=nextZ;
  heroScene.modelInstance.transform.setToTranslation(playerPos.x,.05f,playerPos.z).rotate(Vector3.Y,180f).scale(1f,1f,1f);
  String animation=(Math.abs(x)+Math.abs(y)>.12f)?"Run_Gun":"Idle_Gun";
  if(!animation.equals(heroAnimation)){heroScene.animationController.setAnimation(animation,-1);heroAnimation=animation;}
  if(Math.abs(playerPos.x)>8.7f&&Math.abs(playerPos.z)<1.8f)notice=airlockOpen?"AIRLOCK OPEN · SAFE DOCK ACCESS":"AIRLOCK ACCESS · USE THE AIRLOCK CONTROL";
  else if(Math.abs(playerPos.x)<2.1f&&playerPos.z>5.5f)notice="MISSION TERMINAL · CHOOSE A DESTINATION";
  else if(Math.abs(playerPos.x+8.1f)<2f&&Math.abs(playerPos.z-6.2f)<2.2f)notice="CREW CORRIDOR · FLIGHT DECK ACCESS";
 }
 @Override public void render(){
  if(initializationFailed)return;
  float dt=Math.min(Gdx.graphics.getDeltaTime(),.04f);
  if(state==State.PLAY)update(dt);else if(state==State.HUB)updateHub(dt);
  Gdx.gl.glViewport(0,0,Gdx.graphics.getWidth(),Gdx.graphics.getHeight());Gdx.gl.glClearColor(.012f,.018f,.038f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
  float cameraZ=state==State.HUB?MathUtils.clamp(playerPos.z+10f,-14f,14f):MathUtils.clamp(playerPos.z+5.2f,-16.4f,16.4f);
  cam.position.set(playerPos.x,state==State.HUB?9f:3.35f,cameraZ);cam.lookAt(playerPos.x,state==State.HUB?.7f:1.05f,playerPos.z);cam.update();
  Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);batch.begin(cam);batch.render(ground,env);
  if(state==State.PLAY){for(ModelInstance c:crystals)batch.render(c,env);for(Shot s:shots){s.visual.transform.setToTranslation(s.p.x,.8f,s.p.z);batch.render(s.visual,env);}}
  batch.end();sceneManager.update(state==State.PLAY||state==State.HUB?dt:0f);sceneManager.render();drawUI();
  if(initializationComplete&&!launchReadySent){launchReadySent=true;if(initializationListener!=null)Gdx.app.postRunnable(()->initializationListener.onReady());}
 }
 Model projectileModel(int type){return type==2?bulletFlame:type==3?bulletLaser:type==4?bulletRocket:type==5?bulletPlasma:bullet;}
 void addShot(Mob target,float spread,float speed,float damage,float life){Shot shot=new Shot();shot.p.set(playerPos.x,.8f,playerPos.z);shot.v.set(target.p.x-playerPos.x,0,target.p.z-playerPos.z).nor().rotate(Vector3.Y,spread).scl(speed);shot.damage=damage*damageMultiplier;shot.life=life;shot.type=weaponType;shot.splash=weaponType==4?2.8f:0f;shot.visual=new ModelInstance(projectileModel(shot.type));shots.add(shot);}
 void fireWeapon(Mob target){
  playSfx(weaponSounds[weaponType]);fire=Math.max(.07f,WEAPON_INTERVALS[weaponType]*(fireInterval/.23f));
  if(weaponType==1){for(int i=-2;i<=2;i++)addShot(target,i*9f,13f,.58f,1.15f);}
  else if(weaponType==2){for(int i=-1;i<=1;i++)addShot(target,i*13f,8f,.72f,.62f);}
  else if(weaponType==3)addShot(target,0,38f,3.2f,1.1f);
  else if(weaponType==4)addShot(target,0,8.5f,6.5f,2.2f);
  else if(weaponType==5)addShot(target,0,12.5f,4.2f,1.5f);
  else addShot(target,0,17f,1.25f,2f);
 }
 void killMob(Mob mob){playSfx(deathSfx);if(mob.extractionBoss){extractionBossDefeated=true;notice="EXTRACTION COMPLETE";playSfx(victorySfx);}sceneManager.removeScene(mob.scene);mobs.removeValue(mob,true);kills++;xp+=1;resources+=mob.boss?20:1;prefs.putInteger("totalResources",prefs.getInteger("totalResources",0)+(mob.boss?20:1));prefs.flush();}
 void update(float dt){vibrationCooldown=Math.max(0,vibrationCooldown-dt);elapsed+=dt;int currentWave=(int)(elapsed/25)+1;if(currentWave!=wave){wave=currentWave;bossSpawnedThisWave=false;}spawn+=dt;fire-=dt;if(elapsed>=180f&&!extractionBossSpawned){Scene finalBossScene=new Scene(enemyAssets[2].scene);finalBossScene.animationController.setAnimation("Run",-1);sceneManager.addScene(finalBossScene);Mob finalBoss=new Mob(finalBossScene,playerPos.x+12,playerPos.z+12,140f,.9f,true,2.25f);finalBoss.extractionBoss=true;mobs.add(finalBoss);extractionBossSpawned=true;notice="EXTRACTION GUARDIAN DEPLOYED";} if(spawn>Math.max(.22f,1.15f-wave*.06f)){spawn=0;int n=1+(int)(wave/3);for(int i=0;i<n;i++){float a=rng.nextFloat()*6.28f;float x=playerPos.x+(float)Math.cos(a)*13,z=playerPos.z+(float)Math.sin(a)*13;int type=wave>3&&rng.nextFloat()<.22f?2:rng.nextInt(2);Scene enemyScene=new Scene(enemyAssets[type].scene);String anim=type==1?"Idle":"Walk";enemyScene.animationController.setAnimation(anim,-1);sceneManager.addScene(enemyScene);mobs.add(new Mob(enemyScene,x,z,type==2?8:3,type==1?1.6f:2.0f,false,type==2?1.15f:1f));}if(elapsed>75&&wave>=5&&wave%5==0&&!bossSpawnedThisWave&&!extractionBossSpawned&&mobs.size<30){Scene bossScene=new Scene(enemyAssets[2].scene);bossScene.animationController.setAnimation("Run",-1);sceneManager.addScene(bossScene);mobs.add(new Mob(bossScene,playerPos.x+10,playerPos.z+10,65,.8f,true,1.8f));bossSpawnedThisWave=true;}}
 float mx=0,my=0;if(Gdx.input.isTouched()){float x=Gdx.input.getX(),y=Gdx.graphics.getHeight()-Gdx.input.getY();if(x<Gdx.graphics.getWidth()*.42f&&y<Gdx.graphics.getHeight()*.72f){dragging=true;joyX=MathUtils.clamp((x-Gdx.graphics.getWidth()*.16f)/(Gdx.graphics.getWidth()*.13f),-1,1);joyY=MathUtils.clamp((y-Gdx.graphics.getHeight()*.25f)/(Gdx.graphics.getHeight()*.13f),-1,1);} }else{dragging=false;joyX=joyY=0;}mx=joyX*sensitivity;my=joyY*sensitivity;float nextX=MathUtils.clamp(playerPos.x+mx*dt*7f,-15.2f,15.2f);float nextZ=MathUtils.clamp(playerPos.z-my*dt*7f,-15.2f,15.2f);if(!blockedByShipConsole(nextX,playerPos.z))playerPos.x=nextX;if(!blockedByShipConsole(playerPos.x,nextZ))playerPos.z=nextZ;heroScene.modelInstance.transform.setToTranslation(playerPos.x,.05f,playerPos.z).rotate(Vector3.Y,180f).scale(1f,1f,1f);String nextHeroAnim=(Math.abs(mx)+Math.abs(my)>.12f)?"Run_Gun":"Idle_Gun";if(!nextHeroAnim.equals(heroAnimation)){heroScene.animationController.setAnimation(nextHeroAnim,-1);heroAnimation=nextHeroAnim;}
 Mob target=null;float best=99999;for(Mob m:mobs){if(m.boss&&!m.phaseTwo&&m.hp<(m.scale>2f?70f:32.5f)){m.phaseTwo=true;m.speed*=1.65f;m.scale*=1.12f;m.scene.animationController.setAnimation("AttackAuto",-1);notice="BOSS PHASE II — ENRAGED";}float dx=playerPos.x-m.p.x,dz=playerPos.z-m.p.z,len=(float)Math.sqrt(dx*dx+dz*dz);if(len<best){best=len;target=m;}float safeLen=Math.max(1f,len);m.p.add(dx/safeLen*m.speed*dt,0,dz/safeLen*m.speed*dt);m.p.x=MathUtils.clamp(m.p.x,-15.2f,15.2f);m.p.z=MathUtils.clamp(m.p.z,-15.2f,15.2f);m.scene.modelInstance.transform.setToTranslation(m.p.x,.0f,m.p.z).rotate(Vector3.Y,(float)Math.sin(elapsed*2+m.p.x)*12f).scale(m.scale,m.scale,m.scale);if(len<1.5f){hp-=dt*(m.boss?18:8);if(vibrationCooldown<=0){if(vibration)Gdx.input.vibrate(35);playSfx(hitSfx);vibrationCooldown=.35f;}}}
 if(fire<=0&&target!=null)fireWeapon(target);for(int i=shots.size-1;i>=0;i--){Shot s=shots.get(i);s.p.mulAdd(s.v,dt);s.life-=dt;boolean hit=false;for(int j=mobs.size-1;j>=0;j--){Mob m=mobs.get(j);if(Vector2.dst(s.p.x,s.p.z,m.p.x,m.p.z)<(m.boss?1.8f:.85f)){m.hp-=s.damage;hit=true;if(m.hp<=0)killMob(m);if(s.splash>0){for(int k=mobs.size-1;k>=0;k--){Mob other=mobs.get(k);if(other!=m&&Vector2.dst(s.p.x,s.p.z,other.p.x,other.p.z)<s.splash){other.hp-=s.damage*.6f;if(other.hp<=0)killMob(other);}}}break;}}if(hit||s.life<=0)shots.removeIndex(i);}if(xp>=level*7&&!extractionBossDefeated){xp=0;level++;state=State.LEVELUP;playSfx(levelUpSfx);}if(hp<=0){hp=0;reward=resources+kills/3;state=State.GAMEOVER;}else if(extractionBossDefeated){reward=resources+kills/3;state=State.VICTORY;} }
 void drawUI(){
  float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();
  ui.begin();
  if(state==State.MENU){
   center("COSMIC MISFITS",h*.79f,2f);center("SHIPBOARD SURVIVAL",h*.68f,1f);
   panel("READY FOR DEPLOYMENT",new String[]{"START MISSION","SETTINGS"},h*.50f);
  }else if(state==State.HUB){
   drawBanner("FLIGHT DECK  //  SECURE", notice);
    center("LIFETIME MINERALS  "+prefs.getInteger("totalResources",0),h*.78f,.9f);
    panel("SHIP HUB",new String[]{"MISSION TERMINAL","LOADOUT  ·  "+weaponName(weaponType),"AIRLOCK  ·  "+(airlockOpen?"OPEN":"SEALED"),"SETTINGS","MAIN MENU"},h*.54f);
   drawJoystick(w,h);
  }else if(state==State.MISSION){
   drawBanner("MISSION TERMINAL  //  SAFE", "Select a destination before entering combat.");
   panel("CAVE OUTPOST",new String[]{"DEPLOY SURVIVAL RUN","LOADOUT  ·  "+weaponName(weaponType),"BACK TO FLIGHT DECK"},h*.56f);
  }else if(state==State.LOADOUT){
   drawBanner("ARMORY  //  FLIGHT DECK", "Six mission weapons remain available.");
   panel("EQUIPPED  ·  "+weaponName(weaponType),new String[]{"PREVIOUS WEAPON","NEXT WEAPON","BACK TO FLIGHT DECK"},h*.56f);
  }else if(state==State.SETTINGS){
   if(settingsReturn==State.HUB)drawBanner("FLIGHT DECK  //  SECURE","Settings changes save on this device.");
   else if(settingsReturn==State.MENU){center("COSMIC MISFITS",h*.79f,2f);center("SYSTEM CONFIGURATION",h*.68f,1f);}
   else drawCombatHud(w,h);
   panel("SETTINGS",new String[]{"MUSIC VOLUME  "+(int)(musicVol*100),"SFX VOLUME  "+(int)(sfxVol*100),"GRAPHICS  "+new String[]{"LOW","MEDIUM","HIGH"}[quality],"VIBRATION  "+(vibration?"ON":"OFF"),"SENSITIVITY  "+String.format("%.1f",sensitivity),"BACK"},h*.61f);
  }else{
   drawCombatHud(w,h);
   if(state==State.PAUSE)panel("PAUSED",new String[]{"RESUME","SETTINGS","RESTART","RETURN TO SHIP","MAIN MENU"},h*.58f);
   if(state==State.LEVELUP)panel("LEVEL UP  //  CHOOSE UPGRADE",new String[]{"OVERCHARGE  +35% DAMAGE","RAPID FIRE  +25% FIRE RATE","SWITCH WEAPON  "+weaponName((weaponType+1)%6),"REINFORCED SUIT  +30 HP"},h*.56f);
   if(state==State.GAMEOVER){
    drawResultSummary(w,h,false);
    panel("MISSION FAILED",new String[]{"RESTART","RETURN TO SHIP","MAIN MENU"},h*.50f);
   }
   if(state==State.VICTORY){
    drawResultSummary(w,h,true);
    panel("EXTRACTION COMPLETE",new String[]{"RESTART","RETURN TO SHIP","MAIN MENU"},h*.50f);
   }
  }
  ui.end();
 }
 String weaponName(int weapon){return WEAPON_NAMES[weapon];}
 void drawBanner(String title,String subtitle){
  float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight();
  ui.flush();ui.end();shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.015f,.055f,.09f,.92f);shapes.rect(w*.12f,h*.82f,w*.76f,h*.14f);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.12f,.72f,.86f,.95f);shapes.rect(w*.12f,h*.82f,w*.76f,h*.14f);shapes.end();ui.begin();
  center(title,h*.91f,1.15f);center(subtitle,h*.85f,.78f);
 }
 void drawJoystick(float w,float h){
  ui.flush();ui.end();shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.025f,.09f,.14f,.65f);shapes.circle(w*.14f,h*.20f,48f);shapes.setColor(.10f,.48f,.62f,.92f);shapes.circle(w*.14f+joyX*23f,h*.20f+joyY*23f,19f);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.12f,.72f,.86f,.85f);shapes.circle(w*.14f,h*.20f,48f);shapes.end();ui.begin();
 }
 void drawCombatHud(float w,float h){
  Mob activeBoss=null;for(Mob mob:mobs)if(mob.extractionBoss){activeBoss=mob;break;}else if(mob.boss&&activeBoss==null)activeBoss=mob;
  ui.flush();ui.end();shapes.begin(ShapeRenderer.ShapeType.Filled);
  shapes.setColor(.015f,.045f,.075f,.9f);shapes.rect(14,h-112,Math.min(w*.39f,380f),96);
  shapes.setColor(.11f,.18f,.23f,1f);shapes.rect(26,h-48,220,12);shapes.setColor(.12f,.88f,.54f,1f);shapes.rect(26,h-48,220*MathUtils.clamp(hp/100f,0,1),12);
  shapes.setColor(.10f,.16f,.22f,1f);shapes.rect(26,22,w*.34f,8);shapes.setColor(.12f,.78f,.95f,1f);shapes.rect(26,22,w*.34f*MathUtils.clamp(xp/Math.max(1,level*7f),0,1),8);
  shapes.setColor(.025f,.07f,.11f,.78f);shapes.circle(w*.16f,h*.25f,52f);shapes.setColor(.10f,.42f,.58f,.95f);shapes.circle(w*.16f+joyX*27f,h*.25f+joyY*27f,22f);
  if(activeBoss!=null){shapes.setColor(.12f,.14f,.18f,1f);shapes.rect(w*.43f,h-138,w*.26f,10);shapes.setColor(.92f,.18f,.22f,1f);float maxBossHp=activeBoss.extractionBoss?140f:65f;shapes.rect(w*.43f,h-138,w*.26f*MathUtils.clamp(activeBoss.hp/maxBossHp,0,1),10);}
  shapes.end();shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.12f,.72f,.86f,.9f);shapes.rect(14,h-112,Math.min(w*.39f,380f),96);shapes.circle(w*.16f,h*.25f,52f);shapes.end();ui.begin();
  font.draw(ui,"VITALS",26,h-27);font.draw(ui,"HP  "+(int)hp+" / 100",26,h-62);font.draw(ui,"LVL "+level+"   XP "+(int)xp+" / "+(level*7),26,h-88);
  font.draw(ui,"ELIMINATED  "+kills,w*.43f,h-28);font.draw(ui,"MINERALS  "+resources,w*.43f,h-54);font.draw(ui,"WEAPON  "+weaponName(weaponType),w*.65f,h-54);font.draw(ui,notice,w*.43f,h-80);
  if(activeBoss!=null)font.draw(ui,activeBoss.extractionBoss?"EXTRACTION GUARDIAN":"ELITE BOSS",w*.43f,h-118);
  font.draw(ui,String.format("%02d:%02d",(int)elapsed/60,(int)elapsed%60),w*.83f,h-28);
  if(state==State.PLAY)button("Ⅱ",w-52,h-24);
 }
 void drawResultSummary(float w,float h,boolean victory){
  float y=h*.82f;
  font.getData().setScale(.85f);
  font.draw(ui,(victory?"SURVIVAL ":"SURVIVAL  ")+(int)elapsed+" SEC   ·   ELIMINATED "+kills,w*.18f,y);
  font.draw(ui,"LEVEL "+level+"   ·   MINERALS "+resources+"   ·   REWARDS "+reward,w*.18f,y-26f);
  font.getData().setScale(1f);
 }
 void center(String s,float y,float scale){font.getData().setScale(scale);uiLayout.setText(font,s);font.draw(ui,s,(Gdx.graphics.getWidth()-uiLayout.width)/2f,y);font.getData().setScale(1);}
 float buttonHeight(){return MathUtils.clamp(Gdx.graphics.getHeight()*.10f,34f,54f);}
 float buttonWidth(String text){float w=Gdx.graphics.getWidth(),scale=MathUtils.clamp(w/1100f,.82f,1.18f);return Math.min(w*.76f,Math.max(190f,(text.length()*9f+56f)*scale));}
 float panelGap(int count){float h=Gdx.graphics.getHeight(),bh=buttonHeight(),available=(h-84f-bh)/Math.max(1,count-1);return Math.min(58f,Math.min(Math.max(32f,bh+5f),available));}
 float panelFirstY(float desiredY,int count){float h=Gdx.graphics.getHeight(),gap=panelGap(count),min=27f+(count-1)*gap+buttonHeight(),max=h-57f;return MathUtils.clamp(desiredY,min,max);}
 void button(String s,float x,float y){
  float w=Gdx.graphics.getWidth(),bh=buttonHeight(),bw=Math.min(buttonWidth(s),w*.76f),textScale=MathUtils.clamp(w/1100f,.82f,1.1f);
  ui.flush();ui.end();
  shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.018f,.075f,.12f,.97f);shapes.rect(x-bw/2f,y-bh+5f,bw,bh);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.12f,.72f,.86f,.98f);shapes.rect(x-bw/2f,y-bh+5f,bw,bh);shapes.end();
  ui.begin();font.getData().setScale(textScale);uiLayout.setText(font,s);font.draw(ui,s,x-uiLayout.width/2f,y-5f);font.getData().setScale(1f);
 }
 void panel(String title,String[] lines,float y){
  float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight(),gap=panelGap(lines.length),first=panelFirstY(y,lines.length),bh=buttonHeight(),panelW=Math.min(w*.8f,Math.max(360f,w*.56f)),x=(w-panelW)/2f,top=first+45f,bottom=first-(lines.length-1)*gap-bh-15f;
  ui.flush();ui.end();
  shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(.012f,.032f,.058f,.96f);shapes.rect(x,bottom,panelW,top-bottom);shapes.end();
  shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(.12f,.72f,.86f,1f);shapes.rect(x,bottom,panelW,top-bottom);shapes.end();
  ui.begin();font.getData().setScale(MathUtils.clamp(w/900f,1f,1.25f));uiLayout.setText(font,title);font.draw(ui,title,(w-uiLayout.width)/2f,first+31f);font.getData().setScale(1f);
  for(int i=0;i<lines.length;i++)button(lines[i],w*.5f,first-i*gap);
 }
 int panelChoice(float touchX,float touchY,float desiredY,String[] lines){
  float gap=panelGap(lines.length),first=panelFirstY(desiredY,lines.length),bh=buttonHeight(),centerX=Gdx.graphics.getWidth()*.5f;
  for(int i=0;i<lines.length;i++){float base=first-i*gap,centerY=base-bh*.5f+5f;if(Math.abs(touchY-centerY)<=bh*.62f&&Math.abs(touchX-centerX)<=buttonWidth(lines[i])*.5f)return i;}
  return -1;
 }
 void openSettings(State from){settingsReturn=from;state=State.SETTINGS;}
 public boolean touchDown(int x,int y,int p,int b){
  playSfx(uiClickSfx);float w=Gdx.graphics.getWidth(),h=Gdx.graphics.getHeight(),yy=h-y;int choice;
  if(state==State.MENU){
   String[] rows={"START MISSION","SETTINGS"};choice=panelChoice(x,yy,h*.50f,rows);
   if(choice==0)startHub();else if(choice==1)openSettings(State.MENU);
  }else if(state==State.HUB){
   String[] rows={"MISSION TERMINAL","LOADOUT  ·  "+weaponName(weaponType),"AIRLOCK  ·  "+(airlockOpen?"OPEN":"SEALED"),"SETTINGS","MAIN MENU"};choice=panelChoice(x,yy,h*.54f,rows);
   if(choice==0)state=State.MISSION;else if(choice==1)state=State.LOADOUT;else if(choice==2)setAirlockOpen(!airlockOpen);else if(choice==3)openSettings(State.HUB);else if(choice==4)state=State.MENU;
  }else if(state==State.MISSION){
   String[] rows={"DEPLOY SURVIVAL RUN","LOADOUT  ·  "+weaponName(weaponType),"BACK TO FLIGHT DECK"};choice=panelChoice(x,yy,h*.56f,rows);
   if(choice==0){playSfx(uiConfirmSfx);startRun();}else if(choice==1)state=State.LOADOUT;else if(choice==2)state=State.HUB;
  }else if(state==State.LOADOUT){
   String[] rows={"PREVIOUS WEAPON","NEXT WEAPON","BACK TO FLIGHT DECK"};choice=panelChoice(x,yy,h*.56f,rows);
   if(choice==0){selectWeapon(weaponType-1);playSfx(uiConfirmSfx);}else if(choice==1){selectWeapon(weaponType+1);playSfx(uiConfirmSfx);}else if(choice==2)state=State.HUB;
  }else if(state==State.PLAY&&x>w-100&&yy>h-100)state=State.PAUSE;
  else if(state==State.PAUSE){
   String[] rows={"RESUME","SETTINGS","RESTART","RETURN TO SHIP","MAIN MENU"};choice=panelChoice(x,yy,h*.58f,rows);
   if(choice==0)state=State.PLAY;else if(choice==1)openSettings(State.PAUSE);else if(choice==2)startRun();else if(choice==3)returnToHub();else if(choice==4)state=State.MENU;
  }else if(state==State.SETTINGS){
   String[] rows={"MUSIC VOLUME  "+(int)(musicVol*100),"SFX VOLUME  "+(int)(sfxVol*100),"GRAPHICS  "+new String[]{"LOW","MEDIUM","HIGH"}[quality],"VIBRATION  "+(vibration?"ON":"OFF"),"SENSITIVITY  "+String.format("%.1f",sensitivity),"BACK"};choice=panelChoice(x,yy,h*.61f,rows);
   if(choice==0){musicVol=(musicVol+.1f)%1.1f;if(bgMusic!=null){bgMusic.setVolume(musicVol);if(musicVol>0&&!bgMusic.isPlaying())bgMusic.play();}}
   else if(choice==1)sfxVol=(sfxVol+.1f)%1.1f;else if(choice==2){quality=(quality+1)%3;buildShipInterior();notice="GRAPHICS PRESET APPLIED · PICKUP DENSITY UPDATES NEXT RUN";}else if(choice==3)vibration=!vibration;else if(choice==4)sensitivity=sensitivity>=1.8f?.6f:sensitivity+.2f;else if(choice==5)state=settingsReturn;
   prefs.putFloat("music",musicVol);prefs.putFloat("sfx",sfxVol);prefs.putInteger("graphics",quality);prefs.putBoolean("vibration",vibration);prefs.putFloat("sensitivity",sensitivity);prefs.flush();
  }else if(state==State.LEVELUP){
   String[] rows={"OVERCHARGE  +35% DAMAGE","RAPID FIRE  +25% FIRE RATE","SWITCH WEAPON  "+weaponName((weaponType+1)%6),"REINFORCED SUIT  +30 HP"};choice=panelChoice(x,yy,h*.56f,rows);
   if(choice==0)damageMultiplier*=1.35f;else if(choice==1)fireInterval=Math.max(.07f,fireInterval*.75f);else if(choice==2){selectWeapon(weaponType+1);notice="WEAPON EQUIPPED: "+weaponName(weaponType);}else if(choice==3)hp=Math.min(100,hp+30);if(choice>=0){playSfx(uiConfirmSfx);state=State.PLAY;}
  }else if(state==State.GAMEOVER){
   String[] rows={"RESTART","RETURN TO SHIP","MAIN MENU"};choice=panelChoice(x,yy,h*.50f,rows);
   if(choice==0)startRun();else if(choice==1)returnToHub();else if(choice==2)state=State.MENU;
  }else if(state==State.VICTORY){
   String[] rows={"RESTART","RETURN TO SHIP","MAIN MENU"};choice=panelChoice(x,yy,h*.50f,rows);
   if(choice==0)startRun();else if(choice==1)returnToHub();else if(choice==2)state=State.MENU;
  }
  return true;
 }
 void disposeModel(Model model){if(model!=null)model.dispose();}
 @Override public void dispose(){
  if(sceneManager!=null)sceneManager.dispose();
  if(bgMusic!=null)bgMusic.dispose();for(Sound sound:weaponSounds)if(sound!=null)sound.dispose();
  if(hitSfx!=null)hitSfx.dispose();if(deathSfx!=null)deathSfx.dispose();if(uiClickSfx!=null)uiClickSfx.dispose();if(uiConfirmSfx!=null)uiConfirmSfx.dispose();if(levelUpSfx!=null)levelUpSfx.dispose();if(victorySfx!=null)victorySfx.dispose();
  for(SceneAsset asset:loadedAssets)asset.dispose();
  if(batch!=null)batch.dispose();if(ui!=null)ui.dispose();if(font!=null)font.dispose();if(shapes!=null)shapes.dispose();
  disposeModel(floor);disposeModel(crystal);disposeModel(bullet);disposeModel(bulletFlame);disposeModel(bulletLaser);disposeModel(bulletRocket);disposeModel(bulletPlasma);
 }
}