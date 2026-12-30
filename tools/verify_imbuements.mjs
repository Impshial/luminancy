// Compare the runtime definitions and resources against the catalog snapshot.
import {readFileSync as read, readdirSync as ls} from 'node:fs'
import assert from 'node:assert/strict'
import {fileURLToPath} from 'node:url'
process.chdir(fileURLToPath(new URL('..', import.meta.url)))
const src='src/main/java/dev/luminancy'
const catalog=read(src+'/Imbuement.java','utf8')
const lang=JSON.parse(read('src/main/resources/assets/luminancy/lang/en_us.json','utf8'))
const handlers=ls(src,{recursive:true}).filter(path=>path.endsWith('.java') && !path.endsWith('Imbuement.java')).map(path=>read(src+'/'+path,'utf8')).join('\n')
const spectra={Impetus:'RED',Ignis:'ORANGE',Lux:'YELLOW',Vita:'GREEN',Nexus:'CYAN',Spatium:'BLUE',Essentia:'VIOLET'}
const rows=read('tools/imbuements.tsv','utf8').trim().split(/\r?\n/).map(x=>x.split('\t'))
const powers=new Set(),families=new Map()
let costs=0
for(const [f,item,id,rank,color,catalyst,cost,overlay,xy] of rows){
  const ability=id.toUpperCase()
  assert(catalog.includes('  '+ability+'(Rank.'+rank+','+spectra[color]+',()->Industry.Catalyst.'+catalyst.replaceAll(' ','_')+','+cost+')'),id)
  assert(overlay && xy && cost.split(',').length===7,id)
  const prefix='imbuement.luminancy.'+id
  for(const key of [prefix,prefix+'.description',prefix+'.'+f.toLowerCase()])assert(lang[key],key)
  assert(new RegExp('\\b'+ability+'\\b').test(handlers),'Missing ability reference '+ability)
  const current=families.get(f)??{item,choices:[],colors:new Set()}
  assert(!current.colors.has(color) && !current.choices.includes(ability) && current.item===item,f)
  current.choices.push(ability)
  current.colors.add(color)
  powers.add(id)
  families.set(f,current)
}
for(const [name,{choices,item}] of families){
  assert(catalog.includes('    '+name+'("'+item+'",'+choices.join(',')+')'),name)
  costs+=choices.length**2
}
assert.deepEqual([families.size,rows.length,powers.size,costs],[78,279,223,1041])
console.log('78 families, 279 pairings, 223 IDs and 1041 prices. Rank, primary, base costs, catalyst, order, text and source references match.')
