// Run with node test-reality.cjs, no credentials or remote calls.
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const html=fs.readFileSync('www/index.html','utf8')
new vm.Script(html.match(/<script>([\s\S]*?)<\/script>/)[1])
const js=fs.readFileSync('www/geometry9.js','utf8')+'\n'+fs.readFileSync('www/reality.js','utf8')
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
// A strip must not form a bow-tie at a short segment or sharp bend.
const cross2=(a,b,c)=>(b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0])
const crosses=(a,b,c,d)=>cross2(a,b,c)*cross2(a,b,d)<-.0001&&cross2(c,d,a)*cross2(c,d,b)<-.0001
for(const f of features.filter(x=>x.properties.kind==='deck')){
 const p=f.geometry.coordinates[0],q=p.map(v=>meters(v,p[0]))
 assert(!crosses(q[0],q[1],q[2],q[3])&&!crosses(q[1],q[2],q[3],q[0]),'self-crossing road strip')
}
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
const under=buildRoads([one(3,10,{tunnel:'yes'})])
assert(!under.features.length&&elevation(under.roads[0],1,.5)<0)
const high=buildRoads([one(10,10,{bridge:'yes',layer:'2'})]).roads[0]
assert(elevation(high,1,.5)>0&&elevation(high,1,0)===0)
const pieces=[one(30,10,{bridge:'yes'}),one(31,10,{bridge:'yes'})]
pieces[1].c=[pieces[0].c.at(-1),[106.002,10]]
pieces[1].tags.layer='5'
const [first,last]=buildRoads(pieces).roads
assert(elevation(first,2,1)>0&&Math.abs(elevation(first,2,1)-elevation(last,1,0))<1e-6)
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
let isNavigating=false,isSimulating=false
assert.deepEqual([0,1,2].map(routeInk),['#20cf72','#ff9d24','#b36afa'])
isSimulating=true;assert.equal(routeInk(2),routePalette[0])
isSimulating=false;isNavigating=true;assert.equal(routeInk(1),routePalette[0])
const short=paintIntervals([[106,10],[106.00003,10],[106.00022,10]],[10,0,0])
assert(!short[1]&&short[2][0]>.25)
const roadA=one(11,10),roadB=one(12,10.00005)
roadA.c=[0,1,2,3,4].map(i=>[106+i*.00012,10])
roadB.c=roadA.c.map(([x,y])=>[x,y+.00005])
for(const road of [roadA,roadB])road.tags.name='A'
const onlyA=buildRoads([roadA]).roads,parallel=buildRoads([roadA,roadB]).roads
const mid=[106.0002,10.000001]
assert(gpsSnapSafe(roadIndex(onlyA),mid,[106.0002,10],90,8))
assert(!gpsSnapSafe(roadIndex(onlyA),mid,[106.0002,10],270,8))
assert(!gpsSnapSafe(roadIndex(parallel),[106.0002,10.000025],[106.0002,10],90,10))
const elevated={...roadA,id:15,tags:{...roadA.tags,bridge:'yes',layer:'1'}}
assert(!gpsSnapSafe(roadIndex(buildRoads([roadA,elevated]).roads),mid,[106.0002,10],90,8))
assert(!gpsSnapSafe(null,mid,[106.0002,10],90,8))
r7Roads.splice(0,r7Roads.length,...buildRoads([roadA,roadB]).roads)
const trip={coords:roadA.c.map(([x,y],i)=>[x,y+(i===2?.000029:.000004)]),spans:[{name:'A',start:0,end:4,bridge:false}]}
const aligned=trip.coords.slice()
alignRuns(trip,aligned)
assert(Math.abs(aligned[2][1]-10)<1e-8)
const reverse={...trip,coords:[...trip.coords].reverse()}
const reversed=reverse.coords.slice()
alignRuns(reverse,reversed)
assert.deepEqual(reversed,reverse.coords)
const gate=gpsGate(),here=[106.75,10.8],far=[106.82,10.85]
assert(gate(here,1000,6,40,1000))
assert(!gate(here,1000,6,40,1010))
assert(!gate(far,2000,6,40,2000))
assert(gate(here,3000,6,40,3001))
assert(!gate(far,4000,6,40,35000))
assert(!gate(far,36000,6,40,36000))
assert(gate(far,38000,6,40,38000))
assert(!gate(here,46000,6,40,38000))
console.log({ways:data.length,roads:roads.length,tagged:roads.filter(r=>r.known).length,features:features.length})
`,context)
