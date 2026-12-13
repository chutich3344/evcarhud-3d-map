// Diagnostic layers are off by default and never affect route computation.
(function(){
  const drawer=document.getElementById('gear-drawer');if(!drawer)return;
  const section=document.createElement('section');section.style.cssText='margin:8px 0;padding:10px;border:1px solid #52677b;border-radius:10px;color:#e2e8f0';
  const labels=[['here','Tuyến HERE gốc'],['osm','Tim đường OSM/tile'],['road','Đa giác mặt đường'],['lane','Vạch và mép đường'],['gps-raw','GPS gốc'],['gps-display','Vị trí xe hiển thị']];
  section.innerHTML='<strong>Đối chiếu hình học</strong><small style="display:block">Chỉ để chẩn đoán, dữ liệu đường có thể ước tính.</small>';
  for(const [key,label] of labels){const line=document.createElement('label');line.style.cssText='display:block;margin-top:7px';const c=document.createElement('input');c.type='checkbox';c.dataset.geometryDebug=key;line.append(c,document.createTextNode(' '+label));section.appendChild(line)}
  const note=document.createElement('small');note.style.display='block';note.textContent='Đa giác giao lộ riêng chưa có trong dữ liệu hiện tại.';section.appendChild(note);drawer.appendChild(section);
  const enabled=()=>new Set([...section.querySelectorAll('input:checked')].map(e=>e.dataset.geometryDebug));
  function refresh(){
    const active=enabled();if(!map)return;
    const id='ev-geometry-debug',old=map.getSource(id);
    if(!active.size){if(old)old.setData({type:'FeatureCollection',features:[]});return}
    if(!map.isStyleLoaded())return;
    const features=[],add=(kind,geometry)=>{if(geometry)features.push({type:'Feature',properties:{debug:kind},geometry})};
    if(active.has('here')){const r=routesData[selectedRouteIdx];if(r?.provider==='HERE'&&r.coords?.length>1)add('here',{type:'LineString',coordinates:r.coords})}
    if(active.has('osm'))for(const e of activeWays)if(e.c?.length>1)add('osm',{type:'LineString',coordinates:e.c});
    if(active.has('road')||active.has('lane'))for(const f of r7Data.features){if(active.has('road')&&f.properties.kind==='deck')add('road',f.geometry);else if(active.has('lane')&&['edge','lane','median'].includes(f.properties.kind))add('lane',f.geometry)}
    if(active.has('gps-raw')&&lastRealPos)add('gps-raw',{type:'Point',coordinates:lastRealPos});
    if(active.has('gps-display')&&currentCarPos)add('gps-display',{type:'Point',coordinates:currentCarPos});
    const data={type:'FeatureCollection',features};if(!old)map.addSource(id,{type:'geojson',data});else old.setData(data);
    const defs=[
      {id:'evdbg-road',type:'fill',filter:['==',['get','debug'],'road'],paint:{'fill-color':'#ffff00','fill-opacity':.22,'fill-outline-color':'#ffff00'}},
      {id:'evdbg-osm',type:'line',filter:['==',['get','debug'],'osm'],paint:{'line-color':'#ff45ed','line-width':2}},
      {id:'evdbg-here',type:'line',filter:['==',['get','debug'],'here'],paint:{'line-color':'#00f7ff','line-width':4}},
      {id:'evdbg-lane',type:'line',filter:['==',['get','debug'],'lane'],paint:{'line-color':'#ffad00','line-width':2}},
      {id:'evdbg-gps',type:'circle',filter:['in',['get','debug'],['literal',['gps-raw','gps-display']]],paint:{'circle-radius':7,'circle-color':['case',['==',['get','debug'],'gps-raw'],'#ff4040','#00ff80'],'circle-stroke-width':2,'circle-stroke-color':'#fff'}}
    ];for(const def of defs)if(!map.getLayer(def.id))map.addLayer({...def,source:id});
  }
  section.addEventListener('change',()=>{try{refresh()}catch(e){logMsg('GEOMETRY_DEBUG',e.name)}});
  setInterval(()=>{if(enabled().size&&!document.hidden)try{refresh()}catch(e){logMsg('GEOMETRY_DEBUG',e.name)}},1500);
})();
