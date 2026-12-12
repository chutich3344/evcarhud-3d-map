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
      const segment={r,i,x,y,dx,dy,len},w=r.width/2+6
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
