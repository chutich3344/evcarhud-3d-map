// V92R8. Lane geometry is for visualization only. Never feed it into maneuver guidance.
let corridor=[], activeWays=[], roadCenter=null, roadEpoch=0, roadPending=false
const roadsReady=fetch('corridor.json').then(r=>r.json()).then(a=>corridor=a).catch(()=>[])
const meters=(a,b)=>[(a[0]-b[0])*109350,(a[1]-b[1])*110600]
const lerpPoint=(a,b,t)=>a.map((x,i)=>x+(b[i]-x)*t)
function nearbyWays(p){
  const ways=corridor.filter(e=>e.c.some(q=>Math.abs(q[0]-p[0])<.0065&&Math.abs(q[1]-p[1])<.0065))
  if(ways.some(e=>e.tags.highway&&e.c.some(q=>Math.hypot(...meters(q,p))<180)))return ways
  const seen=new Set(), tiles=[]
  for(const f of map.querySourceFeatures('openmaptiles',{sourceLayer:'transportation'})){
    const t=f.properties
    if(!/^(motorway|trunk|primary|secondary|tertiary|minor|service|residential)$/.test(t.class))continue
    for(const c of f.geometry.type==='MultiLineString'?f.geometry.coordinates:f.geometry.type==='LineString'?[f.geometry.coordinates]:[]){
      const k=JSON.stringify(c)
      if(seen.has(k)||!c.some(q=>Math.hypot(...meters(q,p))<750))continue
      seen.add(k)
      tiles.push({c,id:f.id,tags:{...t,highway:t.class,bridge:t.brunnel==='bridge'?'yes':'no',tunnel:t.brunnel==='tunnel'?'yes':'no'}})
    }
  }
  return tiles
}
function buildRoads(ways){
  const roads=[],features=[],nodes=new Map(),clearance=new Map()
  for(const {id,c,tags:t} of ways){
    if(!t.highway||c.length<2||t.area==='yes'||t.tunnel==='yes'||+t.layer<0)continue
    const one=['1','yes','-1','true'].includes(String(t.oneway))||t.junction==='roundabout'||t.highway==='motorway'
    const major=/^(trunk|primary|motorway)$/.test(t.highway)
    const n=Number(t.lanes)||(+t['lanes:forward']+ +t['lanes:backward'])
    const known=Number.isInteger(n)&&n>0&&n<=12
    const lanes=known?n:/service|link/.test(t.highway)?1:major?(one?3:4):2
    const w=Number(t.width),width=w/lanes>=2.4&&w/lanes<=5?w:lanes*(major?3.55:3.15)
    const road={id,coords:c,width,lanes,known,one,reverse:t.oneway==='-1',name:t.name,bridge:t.bridge==='yes',level:+t.layer||0,t}
    roads.push(road)
    c.forEach((q,i)=>{const k=q.join()+':'+road.level;nodes.set(k,(nodes.get(k)||0)+(i&&i<c.length-1?2:1));clearance.set(k,Math.max(clearance.get(k)||0,width*.65+1.5))})
  }
  for(const r of roads){
    const {coords:c,width:w,lanes:n,known,one,t}=r
    function add(kind,coordinates,type='LineString'){
      features.push({type:'Feature',properties:{kind,known,way:r.id,level:r.level},geometry:{type,coordinates}})
    }
    const a=r7Offset(c,-w/2),b=r7Offset(c,w/2)
    // Use a shared strip edge at bends. Split at junctions to leave the crossing unpainted.
    for(let i=1;i<c.length;i++)add('deck',[[a[i-1],a[i],b[i],b[i-1],a[i-1]]],'Polygon')
    const junction=c.map(q=>{
      const k=q.join()+':'+r.level
      return nodes.get(k)>2?Math.min(16,clearance.get(k)):0
    })
    for(let j=0;j<=n;j++){
      const edge=!j||j===n
      const center=!one&&j===(+t['lanes:forward']||n/2)
      const line=r7Offset(c,w*(j/n-.5)+(j===0?.16:j===n?-.16:0))
      let part=[]
      function finish(){if(part.length>1)add(edge?'edge':center?'median':'lane',part);part=[]}
      for(let i=1;i<c.length;i++){
        const d=simDistance(line[i-1],line[i])
        const l=junction[i-1],h=junction[i]
        if(d<=l+h){finish();continue}
        if(!part.length)part.push(lerpPoint(line[i-1],line[i],l/d))
        part.push(lerpPoint(line[i-1],line[i],1-h/d))
        if(h)finish()
      }
      finish()
    }
  }
  return {roads,features}
}
function r7Layers(){
  const src='reality-roads'
  if(!map.getSource(src))map.addSource(src,{type:'geojson',data:r7Data,maxzoom:20,tolerance:.08,attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a> · Làn minh họa'})
  else map.getSource(src).setData(r7Data)
  const before=map.getStyle().layers.find(l=>l.id.startsWith('here-traffic')||l.type==='symbol'||l.id.startsWith('selected-route')||l.id==='evcarhud-3d-arrow-layer'||l.id.startsWith('alt-route'))?.id
  for(const kind of ['deck','edge','median','lane']){
    const id='reality-'+kind, deck=kind==='deck'
    const paint=deck?{'fill-color':dayScene?'#84939f':'#364553','fill-antialias':false}:
      {'line-color':kind==='median'?'#f9cf72':'#ffffff','line-opacity':['case',['get','known'],.95,.52],
       'line-width':['interpolate',['exponential',2],['zoom'],16,.65,19,kind==='median'?2.3:1.45,22,12],
       ...(kind==='lane'?{'line-dasharray':[12,16]}:{})}
    if(!map.getLayer(id))map.addLayer({id,type:deck?'fill':'line',source:src,minzoom:deck?16:16.8,filter:['==',['get','kind'],kind],paint},before)
    else if(deck)map.setPaintProperty(id,'fill-color',paint['fill-color'])
  }
}
async function r7Refresh(){
  if(!map||map.getZoom()<16||roadPending||!map.getSource('openmaptiles'))return
  const p=map.getCenter().toArray()
  if(roadCenter&&simDistance(roadCenter,p)<170)return
  roadPending=true
  try{
    await roadsReady
    activeWays=nearbyWays(p)
    const {roads,features}=buildRoads(activeWays)
    roadCenter=roads.length?p:null;r7Anchor=roadCenter;r7Roads=roads;r7Data.features=features;roadEpoch++
    r7Layers();scheduleFacadeRefresh(true)
    if(routesData.length)renderRoutesOnMap()
  }catch(e){logMsg('R8',e.name)}finally{roadPending=false}
}
// Conservative matching. Keep original coordinates at ambiguous crossings and unmatched levels.
function matchPoint(p,bearing,name,level){
  if(!roadCenter||simDistance(p,roadCenter)>750)return null
  const candidates=[]
  for(const r of r7Roads){
    if(level===true&&!r.bridge)continue
    if(r.level!==0&&level==null&&!name)continue
    if(level!=null&&Boolean(level)!==r.bridge)continue
    if(name&&r.name&&!roadNameEquivalent(name,r.name,p))continue
    if(r.bridge&&!level&&(!name||!r.name))continue
    const c=r.coords
    for(let i=1;i<c.length;i++){
      const a=c[i-1],b=c[i]
      if(p[0]<Math.min(a[0],b[0])-.00006||p[0]>Math.max(a[0],b[0])+.00006||p[1]<Math.min(a[1],b[1])-.00006||p[1]>Math.max(a[1],b[1])+.00006)continue
      const [x,y]=meters(p,a),[u,v]=meters(b,a),t=(x*u+y*v)/(u*u+v*v)
      if(!(t>=0&&t<=1))continue
      const angle=(Math.atan2(u,v)-bearing*Math.PI/180),dot=Math.cos(angle)*(r.reverse?-1:1)
      if((r.one?dot:Math.abs(dot))<.966)continue
      const d=Math.hypot(x-t*u,y-t*v)
      if(d<Math.min(4,r.width*.48))candidates.push({d,r,q:lerpPoint(a,b,t)})
    }
  }
  candidates.sort((a,b)=>a.d-b.d)
  const best=candidates[0]
  if(!best||candidates.some(c=>c.r!==best.r&&c.d-best.d<2))return null
  return best
}
const displayCache=new WeakMap()
function displayRoute(r){
  if(displayCache.get(r)?.epoch===roadEpoch)return displayCache.get(r).points
  let span=0
  const points=r.coords.map((p,i,c)=>{
    if(!i||i===c.length-1)return p
    while(r.spans?.[span+1]?.start<=i)span++
    const s=r.spans?.[span],a=routeBearing(c[i-1],p),b=routeBearing(p,c[i+1])
    if(Math.cos((a-b)*Math.PI/180)<.96)return p
    const hit=matchPoint(p,b,s?.name,s?.bridge)
    return hit&&hit.d<(s?.name?3.6:1.6)?hit.q:p
  })
  for(const s of r.spans||[])matchBridgeSpan(r,s,points)
  displayCache.set(r,{epoch:roadEpoch,points})
  return points
}

// Dimensions above ground are illustrative. Horizontal geometry from OSM.
const saigon=r=>r.bridge&&/^Cầu Sài Gòn/.test(r.name)
function deckZ(r,p){
  if(!saigon(r))return 0
  return Math.min(12,simDistance(p,r.coords[0])*.065,simDistance(p,r.coords.at(-1))*.065)
}
function carDeck(p,b){
  const hit=matchPoint(p,b,null,true)
  return hit?deckZ(hit.r,hit.q):0
}
function infrastructure(local,surface,quad){
  let count=0
  const concrete=[.36,.42,.49],steel=[.59,.69,.74],white=[.95,.95,.93]
  function beam(a,b,w,h,z,col){
    const dx=b[0]-a[0],dy=b[1]-a[1],k=w/(2*Math.hypot(dx,dy))
    if(!Number.isFinite(k))return
    const corner=(q,s)=>[q[0]-dy*k*s,q[1]+dx*k*s]
    const A=corner(a,1),B=corner(b,1),C=corner(b,-1),D=corner(a,-1)
    surface(...[A,B,C,D].map(p=>[...p,z]),col)
    for(const [p,q] of [[A,B],[B,C],[C,D],[D,A]])quad(p,q,z-h,z,col.map(x=>x*.68))
  }
  for(const e of activeWays){
    const rail=e.tags.railway==='subway'&&e.tags.bridge==='yes'
    const road=r7Roads.find(r=>r.id===e.id)
    if(!rail&&(!road||!saigon(road)))continue
    const width=rail?4.4:road.width
    let nextPier=25,dist=0
    for(let i=1;i<e.c.length;i++){
      const p=e.c[i-1],q=e.c[i],a=local(p),b=local(q),len=simDistance(p,q)
      if(len<.1)continue
      const at=(d,o)=>[a[0]+((b[0]-a[0])*d-(b[1]-a[1])*o)/len,a[1]+((b[1]-a[1])*d+(b[0]-a[0])*o)/len]
      const height=d=>rail?13:deckZ(road,lerpPoint(p,q,d/len))
      while(nextPier<dist+len){
        const d=nextPier-dist,h=height(d)
        if(h>3&&Math.hypot(...at(d,0))<600){
          beam(at(d,-.8),at(d,.8),2.3,h-.7,h-.7,concrete)
          beam(at(d,-width*.4),at(d,width*.4),2.6,1.2,h-.6,steel)
        }
        nextPier+=rail?32:54
      }
      for(let d=0;d<len;d+=9){
        const end=Math.min(len,d+9)
        if(Math.hypot(...at(d,0))>640)continue
        const strip=(o,w,z,col,to=end)=>{
          const pt=(s,l)=>[...at(s,l),height(s)+z]
          surface(pt(d,o-w/2),pt(to,o-w/2),pt(to,o+w/2),pt(d,o+w/2),col)
        }
        strip(0,width,0,rail?concrete:dayScene?[.27,.32,.37]:[.043,.067,.091])
        for(const side of [-1,1]){
          const o=side*width/2
          surface([...at(d,o),height(d)],[...at(end,o),height(end)],[...at(end,o),height(end)-1.2],[...at(d,o),height(d)-1.2],concrete)
          strip(o,.23,1,steel)
          beam(at(d,o),at(d+.18,o),.2,1,height(d)+1,steel)
          strip(rail?side*.75:o-side*.22,.16,.08,rail?steel:white)
        }
        if(!rail)for(let j=1;j<road.lanes;j++)strip(width*(j/road.lanes-.5),.16,.09,white,Math.min(end,d+3.5))
        count++
      }
      dist+=len
    }
  }
  const station=activeWays.find(e=>e.id===1046206881)
  if(station&&Math.hypot(...local(station.c[0]))<520){
    const a=local(station.c[1]),b=local(lerpPoint(station.c[4],station.c[5],.5))
    const pt=(t,y)=>[a[0]+(b[0]-a[0])*t+.19*y,a[1]+(b[1]-a[1])*t+.982*y]
    beam(a,b,21,1.5,13.25,steel)
    for(let i=0;i<16;i++){
      for(const s of [-1,1]){
        beam(pt(i/16,s*9),pt(i/16+.006,s*9),.45,6,19,steel)
        if(i%3===0)beam(pt(i/16,s*5),pt(i/16+.018,s*5),2,12,12,concrete)
      }
    }
    for(let i=-11;i<11;i++)beam(pt(0,i),pt(1,i),1.08,.45,21-i*i*.017,i%5?[.37,.58,.67]:steel)
    count++
  }
  const r=routesData[selectedRouteIdx]
  if(r&&count){
    const c=routeCurve(r).line
    for(let i=1;i<c.length;i++){
      const a=c[i-1],b=c[i],dir=routeBearing(a,b),len=simDistance(a,b)
      if(!roadCenter||simDistance(a,roadCenter)>900||len>2000)continue
      for(let d=0;d<len;d+=8){
        const p=lerpPoint(a,b,d/len),q=lerpPoint(a,b,Math.min(1,(d+8)/len)),z=carDeck(p,dir)
        if(z>.2){
          const A=local(p),B=local(q),h=carDeck(q,dir)||z
          const dx=B[0]-A[0],dy=B[1]-A[1],l=Math.hypot(dx,dy)
          if(l<.01)continue
          const pt=(t,o)=>[A[0]+t*dx-o*dy/l,A[1]+t*dy+o*dx/l,z+t*(h-z)+.22]
          surface(pt(-.01,-.86),pt(1.01,-.86),pt(1.01,.86),pt(-.01,.86),[.012,.65,.22])
          if(d%40===0&&l>5){
            const mark=(t,o)=>{const a=pt(t,o);a[2]+=.08;return a}
            for(const side of [-1,1])surface(mark(.22,side*.56),mark(.4,0),mark(.48,0),mark(.3,side*.56),white)
          }
        }
      }
    }
  }
  return count
}
function createNavigationArrow(){
  const g=new THREE.Group()
  const paint=(color,metalness=.22)=>new THREE.MeshStandardMaterial({color,metalness,roughness:.34,side:THREE.DoubleSide})
  const glow=color=>new THREE.MeshBasicMaterial({color,side:THREE.DoubleSide})
  const snow=paint(0xffffff,.1),glass=paint(0x102033,.46),dark=paint(0x12171e),alloy=paint(0xc5d3e0,.5),red=glow(0xff172e)
  function add(geo,mat,x=0,y=0,z=0){
    const m=new THREE.Mesh(geo,mat);m.position.set(x,y,z);g.add(m);return m
  }
  function box(w,l,h,mat,x,y,z){return add(new THREE.BoxGeometry(w,l,h),mat,x,y,z)}
  // Smooth longitudinal loft with rounded transverse sections and tapered shoulders.
  function loft(profile,material){
    const curves=[0,1,2,3].map(j=>new THREE.SplineCurve(profile.map((p,i)=>new THREE.Vector2(i,p[j]))))
    const v=[],idx=[],n=32
    for(let i=0;i<=48;i++){
      const [y,w,lo,hi]=curves.map(c=>c.getPoint(i/48).y)
      const rounded=x=>Math.sign(x)*Math.pow(Math.abs(x),.4)
      for(let j=0;j<n;j++){
        const a=j*2*Math.PI/n,t=(1+rounded(Math.sin(a)))/2
        v.push(rounded(Math.cos(a))*w*(1-.085*t),y,lo+t*(hi-lo))
        if(i){const l=(i-1)*n+j,r=(i-1)*n+(j+1)%n;idx.push(l,l+n,r,r,l+n,r+n)}
      }
    }
    for(let j=1;j<n-1;j++){const k=48*n;idx.push(0,j,j+1,k,k+j+1,k+j)}
    const geo=new THREE.BufferGeometry()
    geo.setAttribute('position',new THREE.Float32BufferAttribute(v,3));geo.setIndex(idx);geo.computeVertexNormals();add(geo,material)
  }
  loft([[-2.31,.74,.43,.95],[-2.20,.94,.36,1.12],[-1.5,1,.32,1.17],[0,.98,.32,1.13],[1.42,.99,.33,1.1],[2.17,.9,.39,.9],[2.31,.73,.46,.78]],snow)
  loft([[-2.12,.78,1.06,1.15],[-1.81,.84,1.05,1.65],[-1.5,.83,1.05,1.77],[.45,.82,1.03,1.74],[1.32,.81,1,1.08]],glass)
  loft([[-1.94,.68,1.67,1.71],[-1.57,.77,1.73,1.81],[.36,.74,1.71,1.79],[.65,.66,1.64,1.7]],snow)
  box(1.6,.22,.055,snow,0,-1.92,1.69)
  box(1.72,.09,.19,dark,0,-2.27,.51)
  box(1.67,.065,.14,glass,0,-2.30,.98)
  box(1.65,.075,.04,red,0,-2.34,1.01)
  box(.47,.04,.14,alloy,0,-2.34,.74)
  box(.58,.04,.045,red,0,-2.04,1.67)
  for(const s of [-1,1]){
    box(.34,.08,.09,red,.66*s,-2.32,.95)
    box(.1,.08,.16,red,.79*s,-2.30,.89)
    box(.38,.09,.07,glow(0xe3faff),s*.63,2.25,.83)
    box(.065,.105,.59,snow,s*.81,-1.92,1.39).rotation.x=-.48
    box(.06,.12,.54,dark,s*.828,-.34,1.38)
    add(new THREE.SphereGeometry(.13,16,8),snow,s*1.03,.66,1.2).scale.set(1,.72,.56)
    for(const y of [-1.47,1.46]){
      add(new THREE.CylinderGeometry(.395,.395,.31,32),dark,s*.893,y,.4).rotation.z=Math.PI/2
      add(new THREE.CylinderGeometry(.26,.26,.03,32),alloy,s*1.05,y,.4).rotation.z=Math.PI/2
      for(let i=0;i<5;i++)box(.024,.046,.46,dark,s*1.07,y,.4).rotation.x=i*Math.PI/5
    }
  }
  const shadow=add(new THREE.CircleGeometry(1,48),new THREE.MeshBasicMaterial({color:0x07141d,opacity:.38,transparent:true,side:THREE.DoubleSide}),0,-.08,.02)
  shadow.scale.set(1.35,2.66,1)
  add(new THREE.RingGeometry(2.55,2.62,96),glow(0x22ddfa),0,0,.045)
  return g
}
let stepPin
function routeSheet(r){
  const sheet=document.querySelector('.bottom-sheet'),list=document.querySelector('#r6-steps')
  stepPin?.remove();stepPin=null;list.replaceChildren()
  sheet.classList.toggle('planned',!!r)
  if(!r){delete sheet.dataset.snap;return}
  document.querySelector("#route-cards").style.gridTemplateColumns="repeat("+Math.min(3,routesData.length)+",1fr)"
  sheet.dataset.snap ||= '1'
  const model=guideModel(r)
  for(const {at,step} of model.steps){
    const btn=document.createElement('button'),[icon,text]=maneuverLabel(step)
    btn.type='button'
    for(const value of [icon,text+' · '+(step.nextName||step.name||step.instruction||'Tiếp tục'),guideDistance(step.distance||0)]){
      const cell=document.createElement('span');cell.textContent=value;btn.appendChild(cell)
    }
    btn.onclick=()=>{
      if(document.documentElement.classList.contains('here-v80'))document.querySelector('#here-v80-mode').click()
      const p=step.maneuver?.location||r.coords[Math.max(0,model.cum.findIndex(d=>d>=at))]
      sheet.dataset.snap='0';followCar=false;stopCameraFollow();stepPin?.remove()
      stepPin=new maplibregl.Marker({color:'#24c8ff'}).setLngLat(p).addTo(map)
      map.easeTo({center:p,zoom:17.8,padding:{top:0,bottom:60,left:0,right:0},duration:450})
    }
    list.appendChild(btn)
  }
  if(!list.children.length)list.textContent='Nhà cung cấp chưa trả chi tiết chặng.'
}
function enableSheet(){
  const sheet=document.querySelector('.bottom-sheet'),handle=document.querySelector('#grip')
  let drag
  handle.onpointerdown=e=>{
    handle.setPointerCapture(e.pointerId)
    drag={y:e.clientY,h:sheet.offsetHeight,s:+sheet.dataset.snap}
    sheet.classList.add('dragging')
  }
  handle.onpointermove=e=>{
    if(!drag)return
    sheet.style.height=Math.min(innerHeight-24,Math.max(126,drag.h+drag.y-e.clientY))+'px'
  }
  handle.onlostpointercapture=e=>{
    if(!drag)return
    const dy=e.clientY-drag.y
    sheet.dataset.snap=String(Math.max(0,Math.min(2,Math.abs(dy)<6?(drag.s+1)%3:Math.abs(dy)>innerHeight*.54?(dy<0?2:0):drag.s-Math.sign(dy))))
    drag=null;sheet.classList.remove('dragging');sheet.style.height=''
  }
  handle.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();sheet.dataset.snap=(+sheet.dataset.snap+1)%3}}
  map.on('click',e=>{
    if(isNavigating||isSimulating||!routesData.length)return
    const {x,y}=e.point
    const layers=routesData.map((_,i)=>'alt-route-layer-'+i).filter(id=>map.getLayer(id))
    if(!layers.length)return
    const hit=map.queryRenderedFeatures([[x-9,y-9],[x+9,y+9]],{layers})[0]
    if(hit)document.querySelectorAll('.rcard')[+hit.layer.id.split('-').pop()]?.click()
  })
}
// Match the complete named bridge span to a single directed OSM way.
// A low residual at one vertex cannot justify a change to a parallel carriageway.
function matchBridgeSpan(r,s,out){
  if(!s.bridge||!s.name||s.end-s.start<3)return
  const sample=r.coords.slice(s.start,s.end+1)
  const options=[]
  for(const road of r7Roads){
    if(!saigon(road)||road.name!==s.name)continue
    const projected=[]
    let sum=0,prev=-1
    for(const [i,p] of sample.entries()){
      const bearing=routeBearing(sample[Math.max(i-1,0)],sample[Math.min(i+1,sample.length-1)])
      let closest
      for(let j=1;j<road.coords.length;j++){
        const a=road.coords[j-1],b=road.coords[j], [x,y]=meters(p,a),[u,v]=meters(b,a)
        if(Math.cos((bearing-routeBearing(a,b))*Math.PI/180)<.93)continue
        const t=Math.min(1,Math.max(0,(x*u+y*v)/(u*u+v*v)))
        const d=Math.hypot(x-t*u,y-t*v)
        if(!closest||d<closest.d)closest={d,q:lerpPoint(a,b,t),index:j+t}
      }
      if(!closest||closest.d>12||closest.index<prev)break
      prev=closest.index;sum+=closest.d;projected.push(closest.q)
    }
    if(projected.length===sample.length)options.push({error:sum/sample.length,projected})
  }
  options.sort((a,b)=>a.error-b.error)
  if(!options.length||options[0].error>6||options[1]?.error-options[0].error<2)return
  options[0].projected.forEach((p,i)=>out[s.start+i]=p)
}
function roadNameEquivalent(a,b,p){
  const clean=x=>normText(x).replace(/^duong /,'')
  const x=clean(a),y=clean(b)
  if(x===y)return true
  return p[0]>106.731&&p[0]<106.754&&p[1]>10.799&&p[1]<10.806&&
    new Set([x,y,'xa lo ha noi','vo nguyen giap']).size===2
}
function addRouteArrows(source){
  if(map.getLayer('r6-route-arrows'))return
  if(!map.hasImage('ev-direction')){
    const c=document.createElement('canvas');c.width=32;c.height=32
    const ctx=c.getContext('2d')
    ctx.lineWidth=5;ctx.strokeStyle='#fff';ctx.lineJoin='round'
    ctx.beginPath();ctx.moveTo(9,6);ctx.lineTo(21,16);ctx.lineTo(9,26);ctx.stroke()
    map.addImage('ev-direction',ctx.getImageData(0,0,32,32),{pixelRatio:2})
  }
  map.addLayer({id:'r6-route-arrows',type:'symbol',source,minzoom:15,layout:{
    'symbol-placement':'line','symbol-spacing':110,'icon-image':'ev-direction','icon-keep-upright':false,
    'icon-rotation-alignment':'map','icon-allow-overlap':true,'icon-ignore-placement':true
  }},map.getLayer('evcarhud-3d-arrow-layer')?'evcarhud-3d-arrow-layer':undefined)
}
// Index buffered road segments once per facade rebuild, not for each tree candidate.
function treeExclusion(local){
  const cells=new Map(),bin=n=>Math.floor(n/40)
  for(const r of r7Roads){
    const pts=r.coords.map(local),margin=r.width/2+6
    for(let i=1;i<pts.length;i++){
      const [x,y]=pts[i-1],[u,v]=pts[i],dx=u-x,dy=v-y,d=dx*dx+dy*dy
      if(!d)continue
      for(let a=Math.max(-10,bin(Math.min(x,u)-margin));a<=Math.min(10,bin(Math.max(x,u)+margin));a++)
        for(let b=Math.max(-10,bin(Math.min(y,v)-margin));b<=Math.min(10,bin(Math.max(y,v)+margin));b++){
          const key=a+','+b
          if(!cells.has(key))cells.set(key,[])
          cells.get(key).push({x,y,dx,dy,d,margin})
        }
    }
  }
  return ([u,v])=>cells.get(bin(u)+','+bin(v))?.some(({x,y,dx,dy,d,margin})=>{
    const t=Math.max(0,Math.min(1,((u-x)*dx+(v-y)*dy)/d))
    return Math.hypot(u-x-dx*t,v-y-dy*t)<margin
  })
}
// Bounded quadratic fillets. Keep original indices for HERE spans and simulation.
function routeCurve(r){
  const points=displayRoute(r),cache=displayCache.get(r)
  if(cache.curve)return cache.curve
  const corners=new Map(),line=[]
  for(let i=0;i<points.length;i++){
    const p=points[i]
    if(!i||i===points.length-1||!roadCenter||simDistance(p,roadCenter)>850){line.push(p);continue}
    const a=points[i-1],b=points[i+1],u=simDistance(a,p),v=simDistance(p,b)
    const dot=Math.cos((routeBearing(a,p)-routeBearing(p,b))*Math.PI/180)
    if(u<2||v<2||dot<.7||dot>.99995){line.push(p);continue}
    // Midpoint deviation is half the trim distance times sin(turn/2), at most 0.85 m.
    const trim=Math.min(15,.38*u,.38*v,1.7/Math.sqrt((1-dot)/2))
    const l=lerpPoint(p,a,trim/u),h=lerpPoint(p,b,trim/v)
    const at=t=>lerpPoint(lerpPoint(l,p,t),lerpPoint(p,h,t),t)
    corners.set(i,{left:trim/u,right:trim/v,at})
    for(let j=0;j<=6;j++)line.push(at(j/6))
  }
  cache.curve={line,position(i,t){
    const start=corners.get(i),end=corners.get(i+1)
    if(start&&t<start.right)return start.at(.5+.5*t/start.right)
    if(end&&1-t<end.left)return end.at(.5-.5*(1-t)/end.left)
    return lerpPoint(points[i],points[i+1],t)
  }}
  return cache.curve
}
