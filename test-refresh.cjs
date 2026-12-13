const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const ctx=vm.createContext({fetch:async()=>({json:async()=>[]}),console,assert});
vm.runInContext(fs.readFileSync('www/geometry9.js','utf8')+'\n'+fs.readFileSync('www/reality.js','utf8'),ctx);
(async()=>{await vm.runInContext(`(async()=>{
globalThis.document={hidden:false};globalThis.simDistance=(a,b)=>Math.hypot(...meters(a,b));globalThis.center=[106.003,10];
globalThis.map={getZoom:()=>18,getSource:()=>true,getCenter:()=>({toArray:()=>center}),isSourceLoaded:()=>true};
globalThis.r7Roads=[{id:'old'}];globalThis.r7Data={features:[]};globalThis.r7Anchor=null;globalThis.routesData=[];
nearbyWays=()=>[];buildRoads=(w)=>({roads:w,features:[],index:()=>{}});unionDecks=()=>{};updateRoadHeight=()=>{};r7Layers=()=>{};scheduleFacadeRefresh=()=>{};
await roadsReady;roadCenter=[106,10];roadSourceLoaded=true;roadAppliedRevision=0;roadRevision=0;
await r7Refresh();assert.equal(r7Roads[0].id,'old');assert.equal(roadLoadState,'no-road-data');
center=[106,10];nearbyWays=()=>[{id:'new'}];roadRevision=1;await r7Refresh();assert.equal(r7Roads[0].id,'new');assert.equal(roadAppliedRevision,1);assert.equal(roadLoadState,'ready');
})()`,ctx);console.log('Tile retention and source update checks passed')})().catch(e=>{console.error(e);process.exitCode=1})
