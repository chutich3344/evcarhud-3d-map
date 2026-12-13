// Preview identity follows the sorted card index. Guidance always uses green.
const routePalette=Object.freeze(['#20cf72','#ff9d24','#b36afa'])
function routeInk(index){
  return isNavigating||isSimulating?routePalette[0]:routePalette[index]||routePalette[0]
}
// V92R9. Lane geometry is for visualization only. Never feed it into maneuver guidance.
let corridor=[], activeWays=[], roadCenter=null, roadEpoch=0, roadPending=false, roadSourceLoaded=false, roadLoadState='waiting'
const roadsReady=fetch('corridor.json').then(r=>r.json()).then(a=>corridor=a).catch(()=>[])
const meters=(a,b)=>[(a[0]-b[0])*111320*Math.cos(b[1]*Math.PI/180),(a[1]-b[1])*110600]
const lerpPoint=(a,b,t)=>a.map((x,i)=>x+(b[i]-x)*t)
function nearbyWays(p){
  const radius=driveCameraActive()&&qualityPenalty>0 ? .0048 : .0065
  const ways=corridor.filter(e=>e.c.some(q=>Math.abs(q[0]-p[0])<radius&&Math.abs(q[1]-p[1])<radius))
  const seen=new Set(), tiles=[]
  for(const f of map.querySourceFeatures('openmaptiles',{sourceLayer:'transportation'})){
    const t=f.properties
    if(!/^(motorway|trunk|primary|secondary|tertiary|minor|service|residential)$/.test(t.class))continue
    for(const c of f.geometry.type==='MultiLineString'?f.geometry.coordinates:f.geometry.type==='LineString'?[f.geometry.coordinates]:[]){
      const k=JSON.stringify(c)
      if(seen.has(k)||!c.some(q=>Math.hypot(...meters(q,p))<750))continue
      seen.add(k)
      // Avoid painting the same carriageway twice when an OSM corridor and a
      // vector tile cover it. Compare segment direction, level and distance.
      const m=lerpPoint(c[0],c[c.length-1],.5),dir=routeBearing(c[0],c[c.length-1]);
      const covered=ways.some(w=>{
        const wl=w.tags.tunnel==='yes'?-1:w.tags.bridge==='yes'?1:0;
        const tl=t.brunnel==='tunnel'?-1:t.brunnel==='bridge'?1:0;
        if(wl!==tl)return false;
        for(let i=1;i<w.c.length;i++){
          const a=w.c[i-1],b=w.c[i],diff=Math.abs(Math.cos((routeBearing(a,b)-dir)*Math.PI/180));
          if(diff<.97)continue;
          const [x,y]=meters(m,a),[dx,dy]=meters(b,a),n=dx*dx+dy*dy;
          if(n<1)continue;
          const u=Math.max(0,Math.min(1,(x*dx+y*dy)/n));
          if(Math.hypot(x-u*dx,y-u*dy)<8)return true;
        }
        return false;
      });
      if(!covered)tiles.push({c,id:f.id,tags:{...t,highway:t.class,bridge:t.brunnel==='bridge'?'yes':'no',tunnel:t.brunnel==='tunnel'?'yes':'no'}})
    }
  }
  return ways.concat(tiles)
}
function buildRoads(ways){
  const roads=[],features=[],nodes=new Map(),clearance=new Map()
  for(const {id,c,tags:t} of ways){
    if(!t.highway||c.length<2||t.area==='yes')continue
    const one=['1','yes','-1','true'].includes(String(t.oneway))||t.junction==='roundabout'||t.highway==='motorway'
    const major=/^(trunk|primary|motorway)$/.test(t.highway)
    const n=Number(t.lanes)||(+t['lanes:forward']+ +t['lanes:backward'])
    const known=Number.isInteger(n)&&n>0&&n<=12
    const lanes=known?n:null
    const w=/^\d+(?:\.\d+)?\s*m?$/.test(String(t.width))?parseFloat(t.width):NaN,width=w>=2&&w<=55?w:known?n*(major?3.55:3.15):/service|link/.test(t.highway)?4:major?10:6
    const tunnel=t.tunnel==='yes'||+t.layer<0
    const elevated=!tunnel&&((t.bridge&&t.bridge!=='no')||+t.layer>0)
    const road={id,coords:c,width,lanes,known,one,reverse:t.oneway==='-1',name:t.name,tunnel,bridge:!!elevated,level:tunnel?Math.min(-1,+t.layer||-1):elevated?+t.layer||1:0,t}
    roads.push(road)
    c.forEach((q,i)=>{const k=q.join()+':'+road.level;nodes.set(k,(nodes.get(k)||0)+(i&&i<c.length-1?2:1));clearance.set(k,Math.max(clearance.get(k)||0,width*.65+1.5))})
  }
  gradeGraph(roads)
  const index=roadIndex(roads)
  for(const r of roads){
    if(r.tunnel)continue
    const {coords:c,width:w,known,one,t}=r,n=known&&w/r.lanes>=2&&w/r.lanes<=6?r.lanes:1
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
    const ranges=paintIntervals(c,junction)
    for(let j=0;j<=n;j++){
      const edge=!j||j===n
      // Offset runs from the right edge to the left in OSM way direction.
      const forward=Number(t['lanes:forward']),backward=Number(t['lanes:backward'])
      const split=forward>0?forward:backward>0?n-backward:n%2===0?n/2:null
      const center=!one&&j===split
      const line=r7Offset(c,w*(j/n-.5)+(j===0?.16:j===n?-.16:0))
      let part=[]
      function finish(){
        if(part.length>1)clipStripe(part,r,index,pts=>add(edge?'edge':center?'median':'lane',pts))
        part=[]
      }
      for(let i=1;i<c.length;i++){
        if(!ranges[i]){finish();continue}
        const [lo,hi]=ranges[i]
        if(lo)finish()
        if(!part.length)part.push(lerpPoint(line[i-1],line[i],lo))
        part.push(lerpPoint(line[i-1],line[i],hi))
        if(hi<1)finish()
      }
      finish()
    }
  }
  return {roads,features,index}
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
  if(document.hidden||!map||map.getZoom()<16||roadPending||!map.getSource('openmaptiles'))return
  const p=map.getCenter().toArray()
  const loaded=map.isSourceLoaded('openmaptiles');
  if(roadCenter&&simDistance(roadCenter,p)<170&&(roadSourceLoaded||!loaded))return
  roadPending=true
  roadLoadState=loaded?'processing':'loading'
  try{
    await roadsReady
    const nextWays=nearbyWays(p)
    const {roads,features,index}=buildRoads(nextWays)
    // Keep the last successful geometry while the source has no usable roads.
    if(!roads.length){roadLoadState=loaded?'no-road-data':'loading';if(r7Roads.length)return}
    activeWays=nextWays;nearRoad=index;roadSourceLoaded=loaded
    if(roads.length)roadLoadState=loaded?'ready':'loading'
    roadCenter=roads.length?p:null;r7Anchor=roadCenter;r7Roads=roads;r7Data.features=features.filter(f=>f.properties.level===0);roadEpoch++;unionDecks(roadEpoch,r7Data.features)
    updateRoadHeight();if(!map.getSource('reality-roads')||unionStatus!=='pending')r7Layers();scheduleFacadeRefresh(true)
    if(routesData.length)renderRoutesOnMap()
  }catch(e){roadLoadState='error';logMsg('R9',e.name)}finally{roadPending=false}
}
// Conservative matching. Keep original coordinates at ambiguous crossings and unmatched levels.
function matchPoint(p,bearing,name,level){
  if(!roadCenter||simDistance(p,roadCenter)>750)return null
  const candidates=[]
  for(const r of r7Roads){
    if(r.tunnel||level===true&&!r.bridge)continue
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
    if(s?.tunnel)return p
    const hit=matchPoint(p,b,s?.name,s?.bridge)
    return hit&&hit.d<(s?.name?3.6:1.6)?hit.q:p
  })
  alignRuns(r,points)
  for(const s of r.spans||[])matchBridgeSpan(r,s,points)
  displayCache.set(r,{epoch:roadEpoch,points})
  return points
}

// Dimensions above ground are illustrative. Horizontal geometry from OSM.
let nearRoad=null,unionWorker=null,unionStatus='idle'
function unionDecks(epoch,features){
  try{
    if(!unionWorker){
      unionWorker=new Worker('union-worker.js')
      unionWorker.onmessage=({data})=>{
        if(data.epoch!==roadEpoch)return
        if(data.error){unionStatus=data.error;r7Layers();return}
        const lines=r7Data.features.filter(f=>f.properties.kind!=='deck')
        for(const coordinates of data.merged)lines.push({type:'Feature',properties:{kind:'deck',level:0},geometry:{type:'Polygon',coordinates}})
        r7Data.features=lines
        map.getSource('reality-roads')?.setData(r7Data)
        unionStatus='merged:'+data.merged.length
      }
      unionWorker.onerror=()=>{unionStatus='worker-error';unionWorker.terminate();unionWorker=null;r7Layers()}
    }
    unionStatus='pending'
    unionWorker.postMessage({epoch,decks:features.filter(f=>f.properties.kind==='deck').map(f=>f.geometry.coordinates[0])})
  }catch(e){unionStatus=e.name}
}
// Resolve grade using the travel direction and current provider span. When
// alternatives overlap on different levels, prefer ground unless identified.
function carDeck(p,b,span){
  if(!nearRoad)return 0
  let hit,ground=false,ambiguous=false
  nearRoad(p,({r,i,dx,dy},d,t)=>{
    if(d>r.width/2+.8)return
    const cos=Math.cos(Math.atan2(dx,dy)-b*Math.PI/180)
    if((r.one?(r.reverse?-cos:cos):Math.abs(cos))<.84)return
    if(!r.level){ground=true;return}
    if(span?.bridge===true&&!r.bridge||span?.tunnel===true&&!r.tunnel)return
    if(span?.bridge===false&&r.bridge||span?.tunnel===false&&r.tunnel)return
    if(span?.name&&r.name&&!roadNameEquivalent(span.name,r.name,p)&&!span.bridge&&!span.tunnel)return
    const z=elevation(r,i,t)
    if(hit&&Math.abs(hit.d-d)<1.5&&Math.abs(hit.z-z)>2)ambiguous=true
    if(!hit||d<hit.d)hit={d,z}
  })
  if(ambiguous||ground&&!span?.bridge&&!span?.tunnel&&hit?.d>1.2)return 0
  return hit?.z||0
}
let roadHeight=0
function updateRoadHeight(){
  const span=routeSpanAt(currentCarPos)
  const last=roadHeight
  roadHeight=carDeck(currentCarPos,currentHeading,span)
  if((last<-.3)!==(roadHeight<-.3)){
    document.body.classList.toggle('underground',roadHeight<-.3)
    scheduleFacadeRefresh(true)
  }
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
  const bridgeByCoords=new Map(r7Roads.filter(r=>r.level!==0).map(r=>[r.coords,r]))
  for(const e of activeWays){
    const rail=e.tags.railway==='subway'&&e.tags.bridge==='yes'
    const road=bridgeByCoords.get(e.c)
    if(!rail&&!road)continue
    const tunnel=!!road?.tunnel
    if(tunnel&&roadHeight>=-.3)continue
    if(!tunnel&&roadHeight<-.3)continue // cutaway while following the underground level
    const width=rail?4.4:road.width
    const right=r7Offset(e.c,-width/2).map(local),left=r7Offset(e.c,width/2).map(local)
    let nextPier=25,dist=0
    for(let i=1;i<e.c.length;i++){
      const p=e.c[i-1],q=e.c[i],a=local(p),b=local(q),len=simDistance(p,q)
      if(len<.1)continue
      const at=(d,o)=>{
        const t=d/len,w=.5+o/width
        return [0,1].map(k=>{
          const u=right[i-1][k]+w*(left[i-1][k]-right[i-1][k])
          const v=right[i][k]+w*(left[i][k]-right[i][k])
          return u+(v-u)*t
        })
      }
      const height=d=>rail?13:elevation(road,i,d/len)
      while(nextPier<dist+len){
        const d=nextPier-dist,h=height(d)
        if(h>3&&Math.hypot(...at(d,0))<(qualityTier<2?290:520)){
          beam(at(d,-.8),at(d,.8),2.3,h-.7,h-.7,concrete)
          beam(at(d,-width*.4),at(d,width*.4),2.6,1.2,h-.6,steel)
        }
        nextPier+=rail?32:54
      }
      const stride=rail?28:9
      for(let d=0;d<len;d+=stride){
        const end=Math.min(len,d+stride)
        const range=Math.hypot(...at(d,0))
        if(range>(qualityTier<2?320:520))continue
        const strip=(o,w,z,col,to=end)=>{
          const pt=(s,l)=>[...at(s,l),height(s)+z]
          surface(pt(d,o-w/2),pt(to,o-w/2),pt(to,o+w/2),pt(d,o+w/2),col)
        }
        strip(0,width,0,rail?concrete:dayScene?[.27,.32,.37]:[.043,.067,.091])
        for(const side of [-1,1]){
          const o=side*width/2
          if(tunnel){
            surface([...at(d,o),height(d)],[...at(end,o),height(end)],[...at(end,o),height(end)+3],[...at(d,o),height(d)+3],[.10,.16,.22])
            strip(o,.18,2.9,[.9,.73,.41],Math.min(end,d+5))
            strip(o-side*.15,.15,.07,white)
            continue
          }
          surface([...at(d,o),height(d)],[...at(end,o),height(end)],[...at(end,o),height(end)-1.2],[...at(d,o),height(d)-1.2],concrete)
          strip(o,.25,1,steel)
          if(!rail){
            surface([...at(d,o),height(d)],[...at(end,o),height(end)],[...at(end,o),height(end)+.55],[...at(d,o),height(d)+.55],concrete)
            if(range<75&&qualityTier>1)for(let k=d+3;k<end;k+=3)beam(at(k,o),at(k+.14,o),.16,.53,height(k)+1,steel)
          }
          if(range<(qualityTier===1?120:240))beam(at(d,o),at(d+.18,o),.2,1,height(d)+1,steel)
          strip(rail?side*.75:o-side*.22,.16,.08,rail?steel:white)
        }
        if(!rail&&road.known&&width/road.lanes>=2&&width/road.lanes<=6)for(let j=1;j<road.lanes;j++)strip(width*(j/road.lanes-.5),.16,.09,white,Math.min(end,d+3.5))
        count++
      }
      dist+=len
    }
  }
  for(const station of activeWays){
    if(station.tags.building!=='train_station'||station.c.length<4||Math.hypot(...local(station.c[0]))>520)continue
    const pts=station.c.slice(0,-1).map(local)
    const mean=k=>pts.reduce((acc,p)=>acc+p[k],0)/pts.length
    const x=mean(0),y=mean(1)
    let xx=0,yy=0,xy=0
    for(const [u,v] of pts){xx+=(u-x)**2;yy+=(v-y)**2;xy+=(u-x)*(v-y)}
    const theta=Math.atan2(2*xy,xx-yy)/2,ux=Math.cos(theta),uy=Math.sin(theta)
    const along=pts.map(([u,v])=>u*ux+v*uy),across=pts.map(([u,v])=>v*ux-u*uy)
    const min=Math.min(...along),max=Math.max(...along),left=Math.min(...across),right=Math.max(...across)
    const pt=(t,o)=>{
      const d=min+(max-min)*t,k=(left+right)/2+o*(right-left)/21
      return [ux*d-uy*k,uy*d+ux*k]
    }
    beam(pt(0,0),pt(1,0),right-left,1.5,13.25,steel)
    for(let i=0;i<16;i++){
      for(const s of [-1,1]){
        beam(pt(i/16,s*9),pt(i/16+.006,s*9),.45,6,19,steel)
        if(i%3===0)beam(pt(i/16,s*5),pt(i/16+.018,s*5),2,12,12,concrete)
      }
    }
    for(const side of [-1,1]){
      for(let i=0;i<16;i++){
        const start=pt(i/16,side*9.1),end=pt((i+1)/16,side*9.1)
        quad(start,end,13.3,14.4,concrete)
        if(i%4!==1)quad(start,end,14.5,17.8,[.08,.23,.31])
      }
      beam(pt(0,side*10),pt(1,side*10),.4,.38,18.95,[.05,.48,.62])
    }
    for(let i=-11;i<11;i++)beam(pt(0,i),pt(1,i),1.08,.45,21-i*i*.017,i%5?[.37,.58,.67]:steel)
    count++
  }
  const r=routesData[selectedRouteIdx]
  if(r&&count){
    const curve=routeCurve(r),c=curve.line,routeColor=new THREE.Color(routeInk(selectedRouteIdx)).toArray()
    for(let i=1;i<c.length;i++){
      const a=c[i-1],b=c[i],dir=routeBearing(a,b),len=simDistance(a,b)
      if(!roadCenter||simDistance(a,roadCenter)>900||len>2000)continue
      const sourceIndex=curve.indices[i-1]
      const span=r.spans?.find(s=>sourceIndex>=s.start&&sourceIndex<s.end)
      for(let d=0;d<len;d+=6){
        const p=lerpPoint(a,b,d/len),q=lerpPoint(a,b,Math.min(1,(d+6)/len)),z=carDeck(p,dir,span)
        if(z>.12||z<-.12&&roadHeight<-.3){
          const A=local(p),B=local(q),h=carDeck(q,dir,span)
          const dx=B[0]-A[0],dy=B[1]-A[1],l=Math.hypot(dx,dy)
          if(l<.01)continue
          const pt=(t,o)=>[A[0]+t*dx-o*dy/l,A[1]+t*dy+o*dx/l,z+t*(h-z)+.22]
          surface(pt(-.01,-.86),pt(1.01,-.86),pt(1.01,.86),pt(-.01,.86),routeColor)
          if(d%36===0&&l>4){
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
  const paint=(color,metalness=.22)=>new THREE.MeshStandardMaterial({color,metalness,roughness:.28,side:THREE.DoubleSide})
  const glow=color=>new THREE.MeshBasicMaterial({color,side:THREE.DoubleSide})
  const snow=paint(0xfcfdff,.08),glass=paint(0x172b43,.32),dark=paint(0x12171e),alloy=paint(0xc5d3e0,.5),red=glow(0xff172e)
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
  box(.52,.05,.18,dark,0,-2.34,.74)
  box(.44,.055,.115,alloy,0,-2.36,.74)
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
  // Roof rails, satin sill trims, rear diffuser, bumper reflectors and split rear glass.
  const satin=paint(0x657684,.48)
  box(1.54,.055,.045,satin,0,-2.346,.59)
  box(.53,.055,.035,dark,0,-2.06,1.24)
  box(.145,.035,.052,alloy,0,-2.369,.91)
  for(const side of [-1,1]){
    box(.045,1.92,.055,satin,side*.63,-.56,1.801)
    box(.07,1.96,.09,dark,side*.981,0,.404)
    box(.24,.05,.05,red,side*.682,-2.322,.524)
    box(.155,.055,.038,glow(0xff907d),side*.67,-2.371,.982)
    box(.055,.105,.058,alloy,side*.8,-1.96,1.465)
    for(const y of [-.84,.42])box(.028,.23,.033,satin,side*.965,y,1.018)
    for(const y of [-1.47,1.46]){
      const arch=add(new THREE.TorusGeometry(.425,.042,6,22,Math.PI),dark,side*.99,y,.393)
      arch.rotation.set(Math.PI/2,Math.PI/2,0,'ZXY')
    }
  }
  for(const side of [-1,1]){
    box(.055,.44,.07,red,side*.935,-2.035,.975)
    box(.042,.82,.048,satin,side*.929,-1.275,1.107)
    box(.22,.068,.044,alloy,side*.578,-2.307,.458)
  }
  // Flush, rounded rectangular glass panel following the roof crown.
  const roof=new THREE.Shape()
  roof.moveTo(-.47,-1.3);roof.lineTo(.47,-1.3);roof.quadraticCurveTo(.59,-1.3,.59,-1.18)
  roof.lineTo(.59,.09);roof.quadraticCurveTo(.59,.22,.46,.22)
  roof.lineTo(-.46,.22);roof.quadraticCurveTo(-.59,.22,-.59,.09)
  roof.lineTo(-.59,-1.18);roof.quadraticCurveTo(-.59,-1.3,-.47,-1.3)
  const roofGeo=new THREE.ShapeGeometry(roof,5)
  const panel=add(roofGeo,glass,0,0,1.828)
  panel.rotation.x=-.01
  box(1.18,.042,.025,satin,0,-.76,1.835)
  box(.18,.18,.065,snow,0,-1.56,1.817)
  const shadow=add(new THREE.CircleGeometry(1,48),contactShadow(),0,-.08,.02)
  shadow.scale.set(1.8,3.22,1)
  add(new THREE.RingGeometry(2.5,2.59,64),glow(0x22ddfa),0,0,.045)
  return batchVehicle(g)
}
let stepPin
function routeSheet(r){
  const sheet=document.querySelector('.bottom-sheet'),list=document.querySelector('#r6-steps')
  stepPin?.remove();stepPin=null;list.replaceChildren();list.parentElement.scrollTop=0
  sheet.classList.toggle('planned',!!r)
  document.body.classList.toggle('route-preview',!!r)
  if(!r){delete sheet.dataset.snap;return}
  document.querySelector("#route-cards").style.gridTemplateColumns="repeat("+Math.min(3,routesData.length)+",1fr)"
  sheet.dataset.snap ||= '1'
  const model=guideModel(r)
  for(const {at,step} of model.steps){
    const btn=document.createElement('button'),[icon,text]=maneuverLabel(step)
    btn.type='button'
    const arrival=step.maneuver?.type==='arrive'
    const road=step.nextName||step.name
    const title=arrival?'Đến điểm đích':road?text+' · '+road:(step.instruction||text).replace(/\. Đi thêm [\d.,]+ (m|km)\.?$/i,'')
    for(const value of [icon,title,arrival?'':guideDistance(step.distance||0)]){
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
  const head=sheet.querySelector('.sheet-top')
  const observer=new ResizeObserver(()=>{
    const h=sheet.offsetHeight
    document.body.style.setProperty('--sheet-offset',(h+26)+'px')
  })
  observer.observe(sheet)
  function snap(n){
    sheet.dataset.snap=String(Math.max(0,Math.min(2,n)))
    handle.setAttribute('aria-expanded',String(+sheet.dataset.snap>0))
    handle.title=['Mở phương án','Mở chi tiết','Thu gọn'][+sheet.dataset.snap]
  }
  for(const area of [head,handle]){
    area.onpointerdown=e=>{
      if(!sheet.classList.contains('planned')||driveCameraActive()||!e.isPrimary||drag||e.target.closest('#btn-close-route'))return
      area.setPointerCapture(e.pointerId)
      drag={id:e.pointerId,y:e.clientY,h:sheet.offsetHeight,s:+sheet.dataset.snap,t:e.timeStamp}
      sheet.classList.add('dragging')
    }
    area.onpointermove=e=>{
      if(drag?.id!==e.pointerId)return
      sheet.style.height=Math.min(innerHeight-24,Math.max(142,drag.h+drag.y-e.clientY))+'px'
    }
    area.onpointerup=area.onpointercancel=area.onlostpointercapture=e=>{
      if(drag?.id!==e.pointerId)return
      const dy=e.clientY-drag.y,delta=Math.abs(dy),speed=delta/Math.max(1,e.timeStamp-drag.t)
      let n=drag.s
      if(e.type==='pointerup'){
        if(delta<5&&area===handle)n=(n+1)%3
        else if(delta>innerHeight*.55)n=dy<0?2:0
        else if(delta>30||(delta>10&&speed>.45))n-=Math.sign(dy)
      }
      drag=null;sheet.classList.remove('dragging');sheet.style.height='';snap(n)
    }
  }
  handle.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();snap((+sheet.dataset.snap+1)%3)}}
  map.on('click',e=>{
    if(isNavigating||isSimulating||!routesData.length)return
    const {x,y}=e.point
    const layers=routesData.map((_,i)=>'alt-route-layer-'+i).filter(id=>map.getLayer(id))
    if(!layers.length)return
    // Prefer a direct hit on the visible selected line over a hidden alternative.
    const top=map.queryRenderedFeatures(e.point,{layers:[...layers,'selected-route-main']})[0]
    if(top?.layer.id==='selected-route-main')return
    const hit=top||map.queryRenderedFeatures([[x-9,y-9],[x+9,y+9]],{layers})[0]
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
    if(!road.bridge||road.name!==s.name)continue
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
  const clean=x=>normText(x).replace(/^[đd]uong /,'')
  const x=clean(a),y=clean(b)
  if(x===y)return true
  return false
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
  const corners=new Map(),line=[],indices=[]
  for(let i=0;i<points.length;i++){
    const p=points[i]
    if(!i||i===points.length-1||!roadCenter||simDistance(p,roadCenter)>850){line.push(p);indices.push(i);continue}
    const a=points[i-1],b=points[i+1],u=simDistance(a,p),v=simDistance(p,b)
    const dot=Math.cos((routeBearing(a,p)-routeBearing(p,b))*Math.PI/180)
    // Preserve sharp HERE maneuvers. Rounding a junction corner can cross
    // a curb or median when lane geometry is unknown.
    if(u<2||v<2||dot<.8||dot>.99995){line.push(p);indices.push(i);continue}
    // Midpoint deviation is half the trim distance times sin(turn/2), at most 0.85 m.
    const trim=Math.min(21,.48*u,.48*v,(dot<.7?1.25:1.7)/Math.sqrt((1-dot)/2))
    const l=lerpPoint(p,a,trim/u),h=lerpPoint(p,b,trim/v)
    const at=t=>lerpPoint(lerpPoint(l,p,t),lerpPoint(p,h,t),t)
    corners.set(i,{left:trim/u,right:trim/v,at})
    for(let j=0;j<=6;j++){line.push(at(j/6));indices.push(j<3?i-1:i)}
  }
  cache.curve={line,indices,position(i,t){
    const start=corners.get(i),end=corners.get(i+1)
    if(start&&t<start.right)return start.at(.5+.5*t/start.right)
    if(end&&1-t<end.left)return end.at(.5-.5*(1-t)/end.left)
    return lerpPoint(points[i],points[i+1],t)
  }}
  return cache.curve
}

// Compare consecutive directed samples against entire named ways. A close
// point on a parallel branch is insufficient to move the displayed route.
function alignRuns(r,out){
  if(!r.spans?.length||!roadCenter)return
  const runs=[]
  const localSpans=r.spans.filter(span=>!span.bridge&&span.name&&span.start<r.coords.length&&
    r.coords.slice(span.start,span.end).some(p=>simDistance(p,roadCenter)<900))
  for(const road of r7Roads){
    if(!road.name||road.bridge||road.level!==0||!road.one)continue
    const c=road.reverse?[...road.coords].reverse():road.coords
    const xs=c.map(q=>q[0]),ys=c.map(q=>q[1])
    const west=Math.min(...xs)-.00009,east=Math.max(...xs)+.00009,south=Math.min(...ys)-.00009,north=Math.max(...ys)+.00009
    let seq=[]
    function finish(){
      if(seq.length>=3){
        const rms=Math.sqrt(seq.reduce((v,q)=>v+q.d*q.d,0)/seq.length)
        if(rms<=3.2)runs.push({seq,rms,road})
      }
      seq=[]
    }
    for(const span of localSpans){
      if(span.bridge||!span.name)continue
      for(let i=span.start;i<span.end&&i<out.length-1;i++){
        const p=r.coords[i]
        if(p[0]<west||p[0]>east||p[1]<south||p[1]>north||!roadNameEquivalent(span.name,road.name,p))continue
        const dir=routeBearing(r.coords[Math.max(i-1,0)],r.coords[i+1])
        let best
        for(let j=1;j<c.length;j++){
          const a=c[j-1],b=c[j]
          if(Math.cos((dir-routeBearing(a,b))*Math.PI/180)<.88)continue
          const [x,y]=meters(p,a),[u,v]=meters(b,a),t=Math.min(1,Math.max(0,(x*u+y*v)/(u*u+v*v)))
          const d=Math.hypot(x-u*t,y-v*t)
          if(d<8&&(!best||d<best.d))best={d,q:lerpPoint(a,b,t),i,at:j+t}
        }
        if(!best)continue
        const prev=seq.at(-1)
        if(prev&&(prev.i!==i-1||best.at<=prev.at))finish()
        seq.push(best)
      }
    }
    finish()
  }
  const claimed=new Set()
  runs.sort((a,b)=>a.rms-b.rms)
  for(const run of runs){
    const indices=new Set(run.seq.map(q=>q.i))
    if(run.seq.some(q=>claimed.has(q.i)))continue
    const ambiguous=runs.some(other=>other!==run&&Math.abs(other.rms-run.rms)<1.25&&
      other.seq.filter(q=>indices.has(q.i)).length>=3)
    for(const {i,q} of run.seq){
      claimed.add(i)
      out[i]=ambiguous||simDistance(q,r.coords[i])>4?r.coords[i]:q
    }
  }
}
// Measure cutbacks along the complete way, including short intermediate segments.
function paintIntervals(c,junction){
  const dist=[0],blocked=[]
  for(let i=1;i<c.length;i++)dist.push(dist[i-1]+simDistance(c[i-1],c[i]))
  for(let i=0;i<c.length;i++){
    const radius=junction[i]
    if(!radius)continue
    const lo=dist[i]-radius,hi=dist[i]+radius
    if(blocked.length&&blocked.at(-1)[1]>=lo)blocked.at(-1)[1]=Math.max(blocked.at(-1)[1],hi)
    else blocked.push([lo,hi])
  }
  return dist.map((d,i)=>{
    if(!i)return null
    let a=dist[i-1],b=d
    for(const [lo,hi] of blocked){
      if(lo<=a&&hi>a)a=hi
      if(hi>=b&&lo<b)b=lo
    }
    return b-a>.25?[(a-dist[i-1])/(d-dist[i-1]),(b-dist[i-1])/(d-dist[i-1])]:null
  })
}
