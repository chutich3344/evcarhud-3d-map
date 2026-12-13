// Geometry operations use relative metres. Only OSM lane counts produce dividers.
function roadIndex(roads){
  const grid=new Map(),cell=32,lat=roads[0]?.coords[0][1]||0
  const kx=111320*Math.cos(lat*Math.PI/180),ky=110574
  const X=p=>p[0]*kx,Y=p=>p[1]*ky,B=v=>Math.floor(v/cell)
  for(const r of roads){
    const c=r.coords
    for(let i=1;i<c.length;i++){
      const x=X(c[i-1]),y=Y(c[i-1]),u=X(c[i]),v=Y(c[i]),dx=u-x,dy=v-y,len=Math.hypot(dx,dy)
      if(len<.05)continue
      const segment={r,i,x,y,dx,dy,len},w=r.width/2+18
      for(let a=B(Math.min(x,u)-w);a<=B(Math.max(x,u)+w);a++)
        for(let b=B(Math.min(y,v)-w);b<=B(Math.max(y,v)+w);b++){
          const k=a+':'+b
          if(!grid.has(k))grid.set(k,[])
          grid.get(k).push(segment)
        }
    }
  }
  return (p,visit)=>{
    const x=X(p),y=Y(p)
    for(const seg of grid.get(B(x)+':'+B(y))||[]){
      const t=((x-seg.x)*seg.dx+(y-seg.y)*seg.dy)/(seg.len*seg.len)
      if(t<0||t>1)continue
      const d=Math.abs((x-seg.x)*seg.dy-(y-seg.y)*seg.dx)/seg.len
      if(visit(seg,d,t))return true
    }
    return false
  }
}
// Only snap to the route when the underlying carriageway is unambiguous.
// Missing geometry or nearby parallel/stacked candidates leave GPS untouched.
function gpsSnapSafe(query,point,routePoint,heading,accuracy){
  if(typeof query!=='function'||!Number.isFinite(heading))return false
  const candidates=new Map(),radius=Math.min(18,Math.max(6,accuracy))
  query(point,({r,dx,dy},d)=>{
    if(d>radius||d>r.width/2+accuracy)return
    const cos=Math.cos(Math.atan2(dx,dy)-heading*Math.PI/180)
    if((r.one?(r.reverse?-cos:cos):Math.abs(cos))<.707)return
    if(!candidates.has(r)||d<candidates.get(r))candidates.set(r,d)
  })
  const ranked=[...candidates].sort((a,b)=>a[1]-b[1])
  if(!ranked.length||ranked.length>1&&ranked[1][1]-ranked[0][1]<Math.max(3,accuracy*.5))return false
  const road=ranked[0][0];let routeOnRoad=false
  query(routePoint,({r},d)=>{if(r===road&&d<=r.width/2+1){routeOnRoad=true;return true}})
  return routeOnRoad
}
// Follow known HERE vertices only when both ends lie on a short, forward run.
function routeForwardPath(coords,from,to,start,end){
  if(!start||!end||start.distance>1||end.distance>1||end.index<start.index||end.index-start.index>4)return null
  const a=coords[start.index],b=coords[start.index+1],c=coords[end.index],d=coords[end.index+1]
  if(!a||!b||!c||!d)return null
  if(start.index===end.index&&simDistance(a,start.point)>simDistance(c,end.point)+.1)return null
  const points=[from,...coords.slice(start.index+1,end.index+1),to],lengths=[]
  let total=0
  for(let i=1;i<points.length;i++){const n=simDistance(points[i-1],points[i]);lengths.push(n);total+=n}
  if(total>100||total>Math.max(8,simDistance(from,to)*3))return null
  return {points,lengths,total}
}
function routePathPosition(path,t){
  let distance=path.total*Math.max(0,Math.min(1,t))
  for(let i=0;i<path.lengths.length;i++){
    const n=path.lengths[i]
    if(distance<=n||i===path.lengths.length-1)return lerpPoint(path.points[i],path.points[i+1],n?Math.min(1,distance/n):1)
    distance-=n
  }
  return path.points.at(-1)
}
// Bound how quickly a large recovery correction is displayed. This is not
// position prediction and does not change the raw fix used for rerouting.
function gpsBlendDuration(distance,kmh){
  if(distance<=20)return Math.max(350,350+distance*35)
  return Math.min(30000,1050+(distance-20)*1000/Math.max(8,kmh/3.6+8))
}
function gpsInterpolationDuration(distance,kmh,hz){
  const base=gpsBlendDuration(distance,kmh)
  if(kmh<5||!Number.isFinite(hz)||hz<=0)return base
  return Math.max(base,Math.min(1500,1000/hz))
}
// Stop paint inside another carriageway of the same grade. Never cut a
// ground street at a crossing whose only other participant is elevated.
function clipStripe(coords,road,query,emit){
  let part=[]
  function end(){if(part.length>1&&simDistance(part[0],part.at(-1))>1.25)emit(part);part=[]}
  const blocked=p=>query(p,({r},d)=>r!==road&&r.level===road.level&&d<r.width/2+.25)
  for(let i=1;i<coords.length;i++){
    const a=coords[i-1],b=coords[i],count=Math.ceil(simDistance(a,b)/1.35)
    if(!count)continue
    let visible=!blocked(a)
    if(visible&&!part.length)part.push(a)
    for(let j=1;j<=count;j++){
      const p=lerpPoint(a,b,j/count),show=!blocked(p)
      if(visible!==show){
        if(visible){if(j>1)part.push(lerpPoint(a,b,(j-1)/count));end()}
        else part.push(p)
        visible=show
      }
    }
    if(visible)part.push(b)
    else end()
  }
  end()
}
// Propagate the nearest open end through connected bridge ways, so way
// boundaries do not reset the ramp. Height and slope remain illustrative.
function gradeGraph(roads){
  const graph=new Map()
  function node(r,p){
    const id=(r.tunnel?'below':'above')+':'+p.join(',')
    if(!graph.has(id))graph.set(id,{edges:[],dist:Infinity,top:Infinity})
    // OSM layer expresses ordering, not measured storeys. Shared endpoints
    // constrain both sides even when the ordering tag changes mid-span.
    const n=graph.get(id)
    n.top=Math.min(n.top,5.8*Math.min(2,Math.max(1,Math.abs(r.level))))
    return graph.get(id)
  }
  for(const r of roads){
    if(!r.bridge&&!r.tunnel)continue
    const c=r.coords
    r.profile=c.map(p=>node(r,p))
    for(let i=1;i<c.length;i++){
      const a=r.profile[i-1],b=r.profile[i],d=simDistance(c[i-1],c[i])
      a.edges.push([b,d]);b.edges.push([a,d])
    }
  }
  const queue=[...graph.values()].filter(n=>n.edges.length===1)
  for(const n of queue)n.dist=0
  for(let i=0;i<queue.length;i++){
    const n=queue[i]
    for(const [next,d] of n.edges)if(next.dist>n.dist+d){next.dist=n.dist+d;queue.push(next)}
  }
  const limits=[...graph.values()]
  for(let i=0;i<limits.length;i++){
    const n=limits[i]
    for(const [next,d] of n.edges)if(next.top>n.top+d*.04){next.top=n.top+d*.04;limits.push(next)}
  }
  for(const n of graph.values())delete n.edges
}
function elevation(r,i,t){
  if(!r.profile)return 0
  const d=simDistance(r.coords[i-1],r.coords[i])
  const along=Math.min(r.profile[i-1].dist+d*t,r.profile[i].dist+d*(1-t))
  const lo=r.profile[i-1].top,hi=r.profile[i].top
  const top=lo+(hi-lo)*t
  return (r.tunnel?-1:1)*Math.min(top,along*.075)
}
// Combine static vehicle parts sharing the same shader in local coordinates.
function batchVehicle(group){
  const sets=new Map()
  for(const mesh of group.children){
    if(!sets.has(mesh.material))sets.set(mesh.material,[])
    sets.get(mesh.material).push(mesh)
  }
  for(const [material,parts] of sets){
    if(parts.length<2||material.transparent)continue
    const p=[],n=[],indices=[]
    for(const mesh of parts){
      mesh.updateMatrix()
      const geo=mesh.geometry.applyMatrix4(mesh.matrix),offset=p.length/3
      p.push(...geo.attributes.position.array);n.push(...geo.attributes.normal.array)
      for(const index of geo.index.array)indices.push(index+offset)
      group.remove(mesh);geo.dispose()
    }
    const geo=new THREE.BufferGeometry()
    geo.setAttribute('position',new THREE.Float32BufferAttribute(p,3))
    geo.setAttribute('normal',new THREE.Float32BufferAttribute(n,3))
    geo.setIndex(indices);group.add(new THREE.Mesh(geo,material))
  }
  return group
}
// A canopy and a trunk batch per scene. Positions use the local Mercator frame.
function addGrove(parent,trees,tier,day){
  if(!trees.length)return 0
  const canopy=new THREE.IcosahedronGeometry(1,tier>=2?1:0)
  const pos=canopy.getAttribute('position'),shades=[]
  for(let i=0;i<pos.count;i++){
    const z=pos.getZ(i),shade=.69+.24*z+.05*Math.cos(3*pos.getX(i))
    shades.push(shade,shade,shade)
  }
  canopy.setAttribute('color',new THREE.Float32BufferAttribute(shades,3))
  const bark=new THREE.CylinderGeometry(.14,.22,1,6).rotateX(Math.PI/2)
  const crowns=new THREE.InstancedMesh(canopy,new THREE.MeshBasicMaterial({vertexColors:true}),trees.length)
  const trunks=new THREE.InstancedMesh(bark,new THREE.MeshBasicMaterial({color:day?0x726457:0x413c38}),trees.length)
  const obj=new THREE.Object3D()
  trees.forEach(([x,y],i)=>{
    const seed=Math.abs(Math.sin(17*x+y*3)),h=4.1+seed*2.4
    obj.position.set(x,y,h*.27);obj.scale.set(1,1,h*.54);obj.updateMatrix()
    trunks.setMatrixAt(i,obj.matrix)
    obj.position.z=h*.69;obj.scale.set(h*.36,h*.32,h*.41);obj.rotation.z=seed*5;obj.updateMatrix()
    crowns.setMatrixAt(i,obj.matrix)
    const col=new THREE.Color(day?0x47895b:0x286854).lerp(new THREE.Color(day?0x8ca458:0x56845c),seed)
    crowns.setColorAt(i,col)
  })
  crowns.frustumCulled=trunks.frustumCulled=false
  parent.add(crowns,trunks)
  return trees.length*(pos.count+bark.index.count)/3
}
function disposeCity(mesh){
  mesh.traverse(m=>{
    if(m.isInstancedMesh)m.dispose()
    m.material?.dispose();m.geometry?.dispose()
  })
}
function contactShadow(){
  const canvas=document.createElement('canvas')
  canvas.width=canvas.height=96
  const c=canvas.getContext('2d'),radial=c.createRadialGradient(48,48,4,48,48,48)
  radial.addColorStop(0,'rgba(1,9,18,.74)')
  radial.addColorStop(.65,'rgba(3,12,21,.5)')
  radial.addColorStop(1,'rgba(3,12,21,0)')
  c.fillStyle=radial;c.fillRect(0,0,96,96)
  const texture=new THREE.CanvasTexture(canvas)
  return new THREE.MeshBasicMaterial({map:texture,transparent:true,depthWrite:false,side:THREE.DoubleSide})
}
// A single position outlier must not relocate the camera or trigger rerouting.
// Recovery after a long outage needs a second mutually consistent sample.
function gpsGate(){
  let last=null,suspect=null
  return (p,ts,acc,kmh,now)=>{
    if(!Number.isFinite(ts)||ts>now+2000||now-ts>15000||last&&ts<=last.ts)return false
    const candidate={p,ts,acc,kmh}
    if(last){
      const gap=(ts-last.ts)/1000,d=simDistance(last.p,p)
      const maxRate=Math.min(65,Math.max(18,last.kmh/3.6+12,kmh/3.6+10))
      const possible=d<=Math.min(12,gap)*maxRate+Math.min(45,last.acc+acc)+8
      if(!possible){
        if(!suspect||ts<=suspect.ts||ts-suspect.ts>8500||acc>30||
           simDistance(suspect.p,p)>maxRate*(ts-suspect.ts)/1000+Math.max(12,acc)){
          suspect=candidate
          return false
        }
      }
    }
    last=candidate;suspect=null;return true
  }
}
