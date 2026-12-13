const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const ctx=vm.createContext({fetch:async()=>({json:async()=>[]}),console,assert});
vm.runInContext(fs.readFileSync('www/reality.js','utf8'),ctx);
vm.runInContext(`
const qualityPenalty=0,driveCameraActive=()=>true;
const routeBearing=(a,b)=>(Math.atan2((b[0]-a[0])*Math.cos(a[1]*Math.PI/180),b[1]-a[1])*180/Math.PI+360)%360;
const simDistance=(a,b)=>Math.hypot(...meters(a,b)),r7Roads=[];
const osm={id:1,c:[[106,10],[106.001,10]],tags:{highway:'primary',lanes:'2'}};
corridor=[osm];
const feature=(id,c)=>({id,properties:{class:'primary'},geometry:{type:'LineString',coordinates:c}});
const map={querySourceFeatures:()=>[feature(2,[[106,10],[106.001,10]]),feature(3,[[106,10.0004],[106.001,10.0004]])]};
let w=nearbyWays([106.0005,10]);assert.equal(w.length,2);assert.equal(w[0].id,1);assert.equal(w[1].id,3);assert.equal(w[1].tags.lanes,undefined);
roadCenter=[106.001,10];
const turn={coords:[[106,10],[106.001,10],[106.001,10.001]],spans:[]};
assert(routeCurve(turn).line.some(p=>p[0]===106.001&&p[1]===10));
`,ctx);console.log('Road coverage and duplicate checks passed');
