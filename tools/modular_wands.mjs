// Run from the repo root with node tools/modular_wands.mjs. The checked-in JSON is reloadable.
import {mkdirSync,writeFileSync} from "node:fs";
import {dirname} from "node:path";
const data="src/main/resources/data/luminancy/", models="src/main/resources/assets/luminancy/models/item/";
function put(path,object){
  mkdirSync(dirname(path),{recursive:true});
  writeFileSync(path+".json",JSON.stringify(object,null,2)+"\n");
}
const parts=`pronged_housing iron_ingot*2
crown_housing gold_ingot*3
crescent_housing iron_ingot*2 amethyst_shard
halo_housing gold_ingot*2 glowstone_dust
claw_housing steel*4
spiral_housing copper_ingot*3
chalice_housing gold_ingot*2 copper_ingot
floating_housing crying_obsidian ender_pearl
classic_handle stick honeycomb
wrapped_handle stick leather
twisted_handle stick*2 vine
carved_handle stick mangrove_planks
segmented_handle stick iron_nugget*3
natural_handle stick oak_sapling vine
runic_handle stick dark_oak_planks +infused_lumite_shard
metallic_handle steel*2 leather
flat_cap iron_nugget*3
rounded_cap iron_ingot iron_nugget
pointed_cap steel iron_nugget
ring_cap gold_ingot gold_nugget*2
weighted_cap steel gold_nugget
jeweled_cap gold_ingot +infused_lumite_shard
crown_cap gold_ingot gold_nugget*3
banded_cap copper_ingot iron_nugget*2`;
const ranks=["novice","apprentice","adept","expert","master"];
const costs=["","+lumina_core gold_ingot amethyst_shard","+lumina_core*2 diamond emerald",
  "+lumina_core*3 diamond_block +prismatic_thread","+lumina_core*4 netherite_ingot +astral_flux +celestial_thread"];
const id=s=>"luminancy:"+s;
const result=s=>({item:id(s),count:1});
const material=s=>s==="steel"?{tag:"forge:ingots/steel"}:{item:s.startsWith("+")?id(s.slice(1)):"minecraft:"+s};
const grid=s=>s.split(" ").flatMap(key=>{const [name,n]=key.split("*");return Array(Number(n||1)).fill(material(name));});
const shaped=(name,pattern,key,extra={})=>put(data+"recipes/"+name,{type:"minecraft:crafting_shaped",pattern,key,
  result:{...result(name),...extra}});
shaped("luminance_wand_head",[" S ","ICI"],{S:material("+infused_lumite_shard"),C:material("+lumina_core"),I:material("iron_ingot")});
shaped("luminance_wand",["  H"," SL","I  "],{H:material("+luminance_wand_head"),I:material("iron_ingot"),S:material("stick"),L:material("leather")},
  {nbt:{"luminancy:parts":{Color:"white",Part1:"pronged_housing",Part2:"wrapped_handle",Part3:"flat_cap"}}});
for(const row of parts.split("\n")){
  const [name,...inputs]=row.split(" ");
  if(name.endsWith("_housing"))inputs.unshift("+lumina_core");
  const ingredients=grid(inputs.join(" "));
  put(data+"recipes/wand/"+name,{type:"minecraft:crafting_shapeless",ingredients,result:result(name)});
  const unlock=ingredients.find(i=>i.item)?.item??id("steel_ingot");
  put(data+"advancements/recipes/wand/"+name,{parent:"minecraft:recipes/root",
    criteria:{has_material:{trigger:"minecraft:inventory_changed",conditions:{items:[{items:[unlock]}]}}},
    rewards:{recipes:[id("wand/"+name)]}});
  put(models+name,{parent:"minecraft:item/generated",textures:{layer0:id("item/parts/"+name)}});
  put(models+"wand/"+name,{parent:"minecraft:item/generated",textures:{layer0:id("item/wand/"+name)}});
}
for(const color of ["red","orange","yellow","green","cyan","blue","violet"]){
  const wand=color+"_wand_crystal",alchemy=color+"_transmutation_crystal";
  const sprite=name=>({parent:"minecraft:item/generated",textures:{layer0:id("item/"+name)}});
  for(const name of [wand,alchemy])put(models+name,sprite(name));
  put(models+"wand/"+wand,sprite("wand/"+wand));
  const athanor=(name,inputs)=>put(data+"recipes/wand/"+name,{type:id("athanor"),
    ingredients:inputs.map(ingredient=>({ingredient,count:1})),luminall:100,spectra:color,units:10,ticks:100,result:result(name)});
  athanor(wand,[material("+infused_lumite_shard")]);
  athanor(alchemy,[["diamond","amethyst_shard","emerald"].map(material),material("sugar"),material("gunpowder")]);
  const ranked=n=>({...result(wand),...(n?{nbt:{"luminancy:rank":n}}:{})});
  for(let i=1;i<ranks.length;i++){
    put(data+"recipes/wand/"+wand+"_"+ranks[i],{type:id("artisan"),
      ingredients:[{type:"forge:nbt",...ranked(i-1)},...grid(costs[i])],
      luminall:i*250,spectra:"blue",units:i*25,result:ranked(i)});
  }
}
for(const name of ["crystal","glints","runes","jewel"])
  put(models+"wand/"+name,{parent:"minecraft:item/generated",textures:{layer0:id("item/wand/"+name)}});
