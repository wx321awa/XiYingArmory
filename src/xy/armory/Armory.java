package xy.armory;
import com.xiying.boss.WeaponGate;
import java.util.*;
import java.io.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.attribute.*;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;
import static java.lang.Math.*;
public final class Armory extends JavaPlugin implements Listener {
 static final NamespacedKey ID=new NamespacedKey("xiying","relic"), SOUL=new NamespacedKey("xyarmory","souls");
 static final Map<String,Material> kinds=Map.of("holy",Material.GOLDEN_SWORD,"blood",Material.NETHERITE_AXE,"shade",Material.NETHERITE_SWORD,"forge",Material.NETHER_STAR,"ghost",Material.SOUL_LANTERN,"storm",Material.TRIDENT);
 static String type(ItemStack i){
  if(i==null||!i.hasItemMeta())return "";
  String k=i.getItemMeta().getPersistentDataContainer().getOrDefault(ID,PersistentDataType.STRING,"");
  return kinds.get(k)==i.getType()?k:"";
 }
 static String held(Player p){return type(p.getInventory().getItemInMainHand());}
 static class State{
  Map<String,Long> cd=new HashMap<>();
  Map<String,Integer> cuts=new HashMap<>();
  List<Unit> units=new ArrayList<>();
  long domain,cloud,veil,form,pact,combo,next;
  int rage,marks; UUID marked;
  Location circle,sky;
 }
 record Unit(Mob body,String role,long end){}
 Map<UUID,State> all=new HashMap<>();
 Set<String> descriptions=new HashSet<>(); Map<String,List<String>> updates=new HashMap<>();
 Map<?,?> party=Map.of(),playing=Map.of();
 long t;boolean dealing,blink;
 State state(Player p){return all.computeIfAbsent(p.getUniqueId(),u->new State());}
 public void onEnable(){
  try(var reader=new BufferedReader(new InputStreamReader(getResource("legacy.txt"),java.nio.charset.StandardCharsets.UTF_8))){
   reader.lines().forEach(l->{String[] a=l.split("\t");updates.put(a[0],Arrays.asList(a[1].split("\\|")));});
  }catch(Exception e){throw new IllegalStateException(e);}
  try(var r=new BufferedReader(new InputStreamReader(getResource("skills.txt"),java.nio.charset.StandardCharsets.UTF_8))){r.lines().forEach(l->descriptions.add(l.substring(l.indexOf("|")+1).replace("|","\n")));}catch(Exception e){throw new IllegalStateException(e);}
  var d=Bukkit.getPluginManager().getPlugin("XiYingDungeon");
  if(d!=null)try{party=field(d,"party");playing=field(d,"playing");}catch(Exception e){getLogger().warning("Dungeon team lookup unavailable");}
  WeaponGate.bind(id->{
   State s=all.get(id);return s!=null&&s.units.stream().anyMatch(u->u.body.isValid()&&u.end>t);
  },(id,key)->{
   State s=all.get(id);if(s==null)return;
   s.units.removeIf(u->{if(key.equals(machine(u)?"forge":"ghost"))return false;u.body.remove();return true;});
  });
  Bukkit.getPluginManager().registerEvents(this,this);
  Bukkit.getScheduler().runTaskTimer(this,this::pulse,1,2);
  Bukkit.getOnlinePlayers().forEach(this::upgrade);
 }
 Map<?,?> field(Object d,String key)throws Exception{var f=d.getClass().getDeclaredField(key);f.setAccessible(true);return (Map<?,?>)f.get(d);}
 boolean pair(Map<?,?> m,Player p,Player q){var a=m.get(p.getUniqueId());return a!=null&&a==m.get(q.getUniqueId());}
 boolean ally(Player p,Player q){
  if(q.isDead()||q.getGameMode()==GameMode.SPECTATOR)return false;
  if(p==q||pair(playing,p,q))return true;
  if(playing.containsKey(p.getUniqueId())||playing.containsKey(q.getUniqueId()))return false;
  var team=Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(p.getName());
  return pair(party,p,q)||team!=null&&team.hasEntry(q.getName());
 }
 void upgrade(Player p){
  for(ItemStack i:p.getInventory().getContents()){
   if(i==null||!i.hasItemMeta())continue;
   var m=i.getItemMeta();if(!m.hasLore())continue;
   var lines=updates.get(i.getType()+":"+ChatColor.stripColor(String.join("|",m.getLore())));
   if(lines!=null){m.setLore(lines);i.setItemMeta(m);}
  }
 }
 @EventHandler public void join(PlayerJoinEvent e){upgrade(e.getPlayer());}
 @EventHandler public void swap(PlayerItemHeldEvent e){upgrade(e.getPlayer());}
 @EventHandler public void gui(InventoryOpenEvent e){
  if(e.getInventory().getHolder() instanceof org.bukkit.block.BlockState)return; for(var i:e.getInventory().getContents()){
   if(i==null||!i.hasItemMeta())continue;
   var m=i.getItemMeta();if(!m.hasLore())continue;
   var lines=m.getLore();if(lines.stream().anyMatch(l->l.contains("\n")&&descriptions.stream().anyMatch(l::contains))){
    m.setLore(lines.stream().flatMap(l->Arrays.stream(l.replace("\n","\n§b").split("\n"))).toList());i.setItemMeta(m);
   }
  }
 }
 @EventHandler public void block(BlockPlaceEvent e){if(!type(e.getItemInHand()).isEmpty())e.setCancelled(true);}
 boolean enemy(Entity e){return e instanceof Enemy&&e.isValid()&&!e.isDead()&&!e.isInvulnerable()&&!unit(e);}
 List<LivingEntity> mobs(Location c,double r){
  return c.getWorld().getNearbyLivingEntities(c,r).stream().filter(this::enemy).filter(m->near(c,m,r)).sorted(Comparator.comparingDouble(m->m.getLocation().distanceSquared(c))).limit(16).toList();
 }
 boolean near(Location c,Entity m,double r){return c.getWorld()==m.getWorld()&&c.distanceSquared(m.getLocation())<=r*r;}
 void hit(Player p,LivingEntity m,double n){
  if(!enemy(m)||m.getWorld()!=p.getWorld())return;
  boolean prev=dealing;dealing=true;try{WeaponGate.skillHit(p,m,n);}finally{dealing=prev;}
 }
 void area(Player p,Location c,int r,int n){for(var m:mobs(c,r))hit(p,m,n);}
 void dot(Location l,int color){l.getWorld().spawnParticle(Particle.DUST,l,1,0,0,0,0,new Particle.DustOptions(Color.fromRGB(color),1.25f));}
 void ring(Location c,double r,int color){for(int j=0;j<36;j++)dot(c.clone().add(r*cos(j*PI/18),.2,r*sin(j*PI/18)),color);}
 void beam(Location c,Location b,int color){
  if(c.getWorld()!=b.getWorld())return;
  Vector v=b.toVector().subtract(c.toVector()).multiply(.05);
  Location a=c.clone();for(int j=0;j<20;j++)dot(a.add(v),color);
 }
 void wings(Player p,int color){
  var a=p.getLocation().add(0,1,0);double yaw=toRadians(a.getYaw());
  for(int side:new int[]{-1,1})for(int j=1;j<=10;j++){
   double x=side*j*.16;var tip=a.clone().add(cos(yaw)*x,.14*j,sin(yaw)*x);
   for(int k=0;k<4;k++)dot(tip.add(0,-.08*(11-j)/3,0),color);
  }
 }
 void bolt(Player p,LivingEntity m,int damage){var a=m.getLocation();a.getWorld().strikeLightningEffect(a);beam(a,a.clone().add(0,7,0),0x80eeff);hit(p,m,WeaponGate.lightning(p,damage));}
 int souls(Player p){return p.getPersistentDataContainer().getOrDefault(SOUL,PersistentDataType.INTEGER,0);}
 void souls(Player p,int n){p.getPersistentDataContainer().set(SOUL,PersistentDataType.INTEGER,min(100,n));p.sendActionBar("§3魂魄 "+souls(p)+"/100");}
 boolean use(Player p,State s,String k,int sec){
  long left=s.cd.getOrDefault(k,0L)-t;
  if(left>0){p.sendActionBar("§7冷却 "+((left+19)/20)+" 秒");return false;}
  if(!k.equals("save")){
   String weapon=k.substring(0,k.length()-1);
   if(!WeaponGate.cast(p,weapon))return false;
   if(weapon.equals("ghost")||weapon.equals("forge"))WeaponGate.summon(p,weapon);
  }
  s.cd.put(k,t+(k.equals("save")?20L*sec:WeaponGate.ability(p,k,20L*sec)));s.cuts.put(k,0);return true;
 }
 @EventHandler(priority=EventPriority.HIGH) public void click(PlayerInteractEvent e){
  if(e.getHand()!=EquipmentSlot.HAND||!e.getAction().isRightClick())return;
  Player p=e.getPlayer();String k=held(p);if(k.isEmpty()||p.getGameMode()==GameMode.SPECTATOR)return;
  if(e.useItemInHand()==Event.Result.DENY)return;
  e.setCancelled(true);State s=state(p);if(t<s.next)return;s.next=t+4;
  boolean alt=p.isSneaking();String key=k+(alt?"2":"1");Location c=p.getLocation();
  switch(k){
   case "holy"->{
    if(!use(p,s,key,alt?60:20))return;
    if(alt){s.circle=c;s.domain=t+200;}
    else for(Player q:c.getNearbyPlayers(8))if(ally(p,q)&&near(c,q,8)){q.heal(6);beam(q.getLocation(),q.getLocation().add(0,4,0),0xffdd50);}
    ring(c,8,0xffcc33);wings(p,0xffee88);
   }
   case "blood"->{
    if(!use(p,s,key,alt?90:30))return;
    if(alt){s.form=t+300;mod(p,Attribute.MAX_HEALTH,8);mod(p,Attribute.KNOCKBACK_RESISTANCE,1);p.heal(8);wings(p,0xaa0022);}
    else{p.setHealth(p.getHealth()*.7);s.pact=t+240;}
    ring(c,3,0xaa0022);
   }
   case "shade"->{
    var list=mobs(c,10).stream().filter(p::hasLineOfSight).limit(6).toList();
    if(alt&&(list.isEmpty()||!safe(c)))return;
    if(!use(p,s,key,alt?35:20))return;
    if(alt){unveil(p,s);dash(p,c,list);}
    else{s.veil=t+100;for(var effect:List.of(PotionEffectType.INVISIBILITY,PotionEffectType.SPEED))p.addPotionEffect(new PotionEffect(effect,100,effect==PotionEffectType.SPEED?1:0,false,false));}
   }
   case "forge"->{
    Location at=c;
    if(!alt){
     var b=p.getTargetBlockExact(12);if(b==null||s.units.stream().filter(u->u.role.equals("炮塔")).count()>=2){p.sendActionBar("§7瞄准地面，最多两座炮塔");return;}
     at=b.getLocation().add(.5,1,.5);if(!safe(at))return;
    }
    if(use(p,s,key,alt?60:8)){spawn(s,at,alt?"机甲":"炮塔",alt?25:30);ring(at,1,0x88bbbb);}
   }
   case "ghost"->{
    int cost=alt?80:10;
    if(souls(p)<cost){p.sendActionBar("§7魂魄 "+souls(p)+"/"+cost);return;}
    if(s.units.stream().filter(u->!machine(u)).count()+(alt?8:2)>8){p.sendActionBar("§7最多同时召唤8鬼");return;}
    if(!use(p,s,key,alt?60:8))return;
    souls(p,souls(p)-cost);ring(c,2,0x00ffaa);
    for(int j=0;j<12;j++)beam(c.clone().add(-1,j*.24,0),c.clone().add(1,j*.24,0),0x009966);
    for(int j=0;j<(alt?8:2);j++)spawn(s,c,List.of("鬼将","鬼弓","鬼医","自爆恶灵").get(j%4),alt?25:20);
   }
   case "storm"->{
    if(!alt&&mobs(c,10).isEmpty())return;
    if(!use(p,s,key,alt?45:15))return;
    if(alt){s.sky=c;s.cloud=t+160;}
    else{Set<UUID> seen=new HashSet<>();Location a=p.getEyeLocation();
     for(int j=0;j<8;j++){
      var m=mobs(a,j==0?11:7).stream().filter(x->!seen.contains(x.getUniqueId())).findFirst().orElse(null);if(m==null)break;
       seen.add(m.getUniqueId());beam(a,m.getEyeLocation(),0x66ddff);a=m.getEyeLocation();hit(p,m,WeaponGate.lightning(p,10));
     }
    }
   }
  }
 }

 boolean safe(Location a){return a.getWorld().getWorldBorder().isInside(a)&&a.getBlock().isPassable()&&a.clone().add(0,1,0).getBlock().isPassable()&&a.clone().add(0,-1,0).getBlock().getType().isSolid();}
 void dash(Player p,Location start,List<LivingEntity> list){
  if(!safe(start))return;
  blink=true;
  try{
   for(var m:list){
    Location a=m.getLocation().subtract(m.getLocation().getDirection().setY(0).multiply(1.2));
    a.setY(m.getLocation().getBlockY());
    if(!enemy(m)||!safe(a)||!p.hasLineOfSight(m))continue;
    beam(p.getEyeLocation(),m.getEyeLocation(),0x6622aa);
    if(p.teleport(a)&&near(a,p,1)){hit(p,m,14);ring(a,1,0x9911cc);}
   }
  }finally{try{if(p.isOnline()&&!p.isDead()&&p.getWorld()==start.getWorld())p.teleport(start);}finally{blink=false;}}
 }
 void mod(Player p,Attribute attr,int n){
  var a=p.getAttribute(attr);if(a==null)return;
  var key=new NamespacedKey(this,"form");var prev=a.getModifier(key);
  if(prev!=null)a.removeModifier(prev);
  if(n>0)a.addTransientModifier(new AttributeModifier(key,n,AttributeModifier.Operation.ADD_NUMBER));
 }
 void endForm(Player p,State s){if(s.form==0)return;s.form=0;mod(p,Attribute.MAX_HEALTH,0);mod(p,Attribute.KNOCKBACK_RESISTANCE,0);if(p.getHealth()>p.getAttribute(Attribute.MAX_HEALTH).getValue())p.setHealth(p.getAttribute(Attribute.MAX_HEALTH).getValue());}
 void unveil(Player p,State s){
  if(s.veil==0)return;
  for(var effect:List.of(PotionEffectType.INVISIBILITY,PotionEffectType.SPEED)){
   var v=p.getPotionEffect(effect);
   if(v!=null&&!v.hasParticles()&&v.getDuration()<=102&&v.getAmplifier()==(effect==PotionEffectType.SPEED?1:0))p.removePotionEffect(effect);
  }
  s.veil=0;
 }
 @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void attack(EntityDamageByEntityEvent e){
  if(dealing||WeaponGate.internal()||!(e.getDamager() instanceof Player p))return;
  State s=all.get(p.getUniqueId());if(s!=null)unveil(p,s);
  if(!enemy(e.getEntity())||e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK)return;
  LivingEntity m=(LivingEntity)e.getEntity();String k=held(p);
  if(k.equals("shade")&&m.getLocation().getDirection().setY(0).dot(p.getLocation().subtract(m.getLocation()).toVector())<0)e.setDamage(e.getDamage()*1.6);
  if(k.equals("blood")&&s!=null&&s.pact>t)e.setDamage(e.getDamage()*1.4);
 }
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void proc(EntityDamageByEntityEvent e){
  if(dealing||WeaponGate.internal()||!(e.getDamager() instanceof Player p)||!enemy(e.getEntity())||e.getFinalDamage()<=0||e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK)return;
  LivingEntity m=(LivingEntity)e.getEntity();State s=state(p);Location at=m.getLocation();
  switch(held(p)){
   case "blood"->{
    if(t>s.combo)s.rage=0;s.combo=t+80;
    boolean boom=++s.rage>5;if(boom)s.rage=0;
    p.sendActionBar("§c怒气 "+s.rage+"/5");
    if(boom||s.form>t)later(p,at,()->{ring(at,boom?4:2,0xcc0011);area(p,at,boom?4:3,boom?16:6);});
   }
   case "storm"->{
    if(!m.getUniqueId().equals(s.marked)){s.marked=m.getUniqueId();s.marks=0;}
    if(++s.marks>=5){s.marks=0;later(p,at,()->{if(enemy(m))bolt(p,m,14);});}
    p.sendActionBar("§b雷印 "+s.marks+"/5");
   }
  }
 }
 void later(Player p,Location c,Runnable action){Bukkit.getScheduler().runTask(this,()->{if(p.isOnline()&&!p.isDead()&&near(c,p,20))action.run();});}
 @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void guard(EntityDamageEvent e){
  if(!(e.getEntity() instanceof Player q)||e.getCause()==EntityDamageEvent.DamageCause.VOID||e.getCause()==EntityDamageEvent.DamageCause.KILL)return;
  for(var entry:all.entrySet()){
   State s=entry.getValue();if(s.domain<=t||!near(s.circle,q,8))continue;
   Player p=Bukkit.getPlayer(entry.getKey());if(p!=null&&ally(p,q)){e.setDamage(e.getDamage()*.8);break;}
  }
  if(e.getFinalDamage()<q.getHealth())return;
  for(Player p:q.getLocation().getNearbyPlayers(8))if(p!=q&&near(q.getLocation(),p,8)&&!p.isDead()&&held(p).equals("holy")&&ally(p,q)&&use(p,state(p),"save",180)){
   e.setCancelled(true);q.setHealth(1);q.setNoDamageTicks(40);q.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,40,4));wings(q,0xffee66);break;
  }
 }
 boolean unit(Entity e){return e.getScoreboardTags().contains("xyarmory_unit");}
 @EventHandler(ignoreCancelled=true) public void dead(EntityDeathEvent e){
  var m=e.getEntity();if(unit(m)){e.getDrops().clear();e.setDroppedExp(0);return;}
  Player p=m.getKiller();if(p==null||!(m instanceof Enemy))return;
  String current=held(p);
  if(!current.isEmpty()&&WeaponGate.charge(p)){
   state(p).cd.replaceAll((key,end)->key.startsWith(current)&&end>t?max(t,end-20):end);
  }
  if(held(p).equals("ghost"))souls(p,souls(p)+1);
  if(!held(p).equals("shade")||m instanceof Boss||m.getCustomName()!=null||m.getAttribute(Attribute.MAX_HEALTH).getValue()>100)return;
  State s=state(p);for(String key:List.of("shade1","shade2")){
   if(s.cd.getOrDefault(key,0L)>t&&s.cuts.getOrDefault(key,0)<5){s.cd.merge(key,-40L,Long::sum);s.cuts.merge(key,1,Integer::sum);}
  }
 }
 boolean machine(Unit u){return u.role.equals("机甲")||u.role.equals("炮塔");}
 void spawn(State s,Location c,String role,int sec){
  EntityType type=switch(role){case "机甲"->EntityType.IRON_GOLEM;case "炮塔"->EntityType.SHULKER;case "鬼弓"->EntityType.STRAY;case "鬼医"->EntityType.WITCH;case "自爆恶灵"->EntityType.CREEPER;default->EntityType.WITHER_SKELETON;};
  Mob m=(Mob)c.getWorld().spawnEntity(c,type);
  m.addScoreboardTag("xyarmory_unit");m.setAI(false);m.setSilent(true);m.setCollidable(false);m.setPersistent(false);m.setGravity(false);m.setCanPickupItems(false);m.setCustomName("§3"+role);
  if(m.getEquipment()!=null)m.getEquipment().clear();
  s.units.add(new Unit(m,role,t+sec*20));
  c.getWorld().spawnParticle(Particle.SOUL,c,10,.5,.6,.5,.03);
 }
 @EventHandler public void protect(EntityDamageEvent e){if(unit(e.getEntity())&&(!(e instanceof EntityDamageByEntityEvent a)||!enemy(a.getDamager())))e.setCancelled(true);}
 @EventHandler public void target(EntityTargetLivingEntityEvent e){if(unit(e.getEntity())||e.getTarget()!=null&&unit(e.getTarget()))e.setCancelled(true);}
 @EventHandler public void unload(org.bukkit.event.world.EntitiesUnloadEvent e){for(var a:e.getEntities())if(unit(a))a.remove();}
 void fight(Player p,Unit u,int j,boolean second){
  Mob m=u.body;Location c=m.getLocation();
  boolean tower=u.role.equals("炮塔"),med=u.role.equals("鬼医"),ranged=tower||u.role.equals("鬼弓");
  if(machine(u)&&second&&near(c,p,6)&&held(p).equals("forge"))m.heal(2);
  if(med&&second)for(Player q:c.getNearbyPlayers(6))if(near(c,q,6)&&ally(p,q)&&healers.add(q.getUniqueId()))q.heal(1);
  if(tower&&!second)return;
  LivingEntity target=med?null:mobs(c,12).stream().filter(m::hasLineOfSight).findFirst().orElse(null);
  var goal=target==null||!near(c,p,16)?p.getLocation().add(cos(j*2.4)*2,.3,sin(j*2.4)*2):target.getLocation();
  if(!tower&&c.distanceSquared(goal)>1&&(target==null||!ranged||!near(c,p,16))){
   var next=c.clone().add(goal.toVector().subtract(c.toVector()).normalize().multiply(.95));
   if(next.getBlock().isPassable())m.teleport(next);
  }
  if(target==null||!second||!near(c,target,ranged?12:2.6))return;
  if(u.role.equals("自爆恶灵")){ring(c,3,0x33ffaa);area(p,c,3,12);m.remove();return;}
  beam(m.getEyeLocation(),target.getEyeLocation(),machine(u)?0x66ccff:0x00ffaa);hit(p,target,u.role.equals("机甲")?6:tower?3:5);
  if(machine(u)&&near(c,target,3)&&enemy(target))m.damage(3,target);
 }
 final Set<UUID> healers=new HashSet<>(),domains=new HashSet<>();
 void pulse(){
  t+=2;
  boolean second=t%20==0;
  if(second){healers.clear();domains.clear();}
  for(var entry:List.copyOf(all.entrySet())){
   Player p=Bukkit.getPlayer(entry.getKey());State s=entry.getValue();
   if(p==null){if(s.cd.values().stream().allMatch(v->v<=t))all.remove(entry.getKey());continue;}
   if(p.isDead()||p.getGameMode()==GameMode.SPECTATOR){reset(p);continue;}
   if(s.veil>0&&s.veil<=t)s.veil=0;
   if(s.form>0&&s.form<=t)endForm(p,s);
   if(t%10!=0)continue;
   if(s.form>t)wings(p,0x990011);
   if(s.domain>=t){
    ring(s.circle,8,0xffcc55);
    if(second)for(Player q:s.circle.getNearbyPlayers(8))if(near(s.circle,q,8)&&ally(p,q)&&domains.add(q.getUniqueId()))q.heal(1);
   }
   if(s.cloud>=t){
    var a=s.sky.clone().add(0,6,0);a.getWorld().spawnParticle(Particle.CLOUD,a,18,2,.3,2,.01);ring(a,2+sin(t*.2),0x66ccff);
    if(second){var list=mobs(s.sky,10);if(!list.isEmpty())bolt(p,list.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(list.size())),8);}
   }
   int j=0;
   for(Unit u:List.copyOf(s.units)){
    if(!u.body.isValid()||t>=u.end||!near(p.getLocation(),u.body,32)){u.body.remove();s.units.remove(u);}
    else fight(p,u,++j,second);
   }
  }
 }
 void reset(Player p){
  State s=all.get(p.getUniqueId());if(s==null)return;
  s.units.forEach(u->u.body.remove());s.units.clear();endForm(p,s);unveil(p,s);
  s.domain=s.cloud=s.pact=0;s.rage=s.marks=0;s.circle=s.sky=null;
 }
 @EventHandler public void quit(PlayerQuitEvent e){reset(e.getPlayer());}
 @EventHandler public void death(PlayerDeathEvent e){reset(e.getEntity());}
 @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void teleport(PlayerTeleportEvent e){if(!blink||e.getFrom().getWorld()!=e.getTo().getWorld())reset(e.getPlayer());}
 public void onDisable(){WeaponGate.bind(id->false,(id,key)->{});Bukkit.getOnlinePlayers().forEach(this::reset);all.clear();}
}



