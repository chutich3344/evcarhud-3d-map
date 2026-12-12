// Run with node test-reality.cjs, no credentials or remote calls.
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const html=fs.readFileSync('www/index.html','utf8')
new vm.Script(html.match(/<script>([\s\S]*?)<\/script>/)[1])
const js=fs.readFileSync('www/reality.js','utf8')
const offset=html.slice(html.indexOf('function r7Offset'),html.indexOf('function r7Offset')+html.slice(html.indexOf('function r7Offset')).indexOf('\n    }')+6)
const context=vm.createContext({fetch:async()=>({json:()=>[]}),assert,console,data:JSON.parse(fs.readFileSync('www/corridor.json','utf8'))})
vm.runInContext(offset+'\n'+js,context)
vm.runInContext(`
const simDistance=(a,b)=>Math.hypot(...meters(a,b))
const normText=s=>s.toLowerCase()
const routeBearing=(a,b)=>Math.atan2(...meters(b,a))*180/Math.PI
const {roads,features}=buildRoads(data)
assert(roads.length>1000)
assert(features.every(f=>f.geometry.coordinates.flat(2).every(Number.isFinite)))
for(const f of features.filter(f=>f.geometry.type==='Polygon')){
 const c=f.geometry.coordinates[0]
 assert.deepEqual(c[0],c.at(-1))
}
const one=(id,y,extra={})=>({id,c:[[106,y],[106.001,y],[106.0011,y+.0001]],tags:{highway:'primary',lanes:'3',oneway:'yes',...extra}})
const test=buildRoads([one(1,10)])
assert.equal(test.features.filter(f=>f.properties.kind==='lane').length,2)
assert.equal(test.features.filter(f=>f.properties.kind==='edge').length,2)
assert(Math.abs(test.roads[0].width-10.65)<.01)
assert(!buildRoads([one(2,10,{lanes:undefined})]).roads[0].known)
assert(!buildRoads([one(3,10,{tunnel:'yes'})]).roads.length)
roadCenter=[106.0005,10];const r7Roads=test.roads
assert.equal(matchPoint(roadCenter,90)?.r.id,1)
const noTrees=treeExclusion(q=>meters(q,roadCenter))
assert(noTrees([0,0]))
assert(!noTrees([0,-40]))
assert(!matchPoint(roadCenter,270))
assert(!matchPoint(roadCenter,90,null,true))
r7Roads.push(...buildRoads([one(4,10.00002)]).roads)
assert(!matchPoint([106.0005,10.00001],90))
const round=one(5,10,{junction:'roundabout'})
round.c.push([106,10.00012],round.c[0])
assert(buildRoads([round]).features.length>4)
const t=one(6,10);t.c=[[106.001,10],[106.001,10.0003]]
const junction=buildRoads([one(1,10),t])
assert(junction.features.filter(f=>f.properties.kind==='lane').length>4)
console.log({ways:data.length,roads:roads.length,tagged:roads.filter(r=>r.known).length,features:features.length})
`,context)
