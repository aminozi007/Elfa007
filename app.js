var $=function(i){return document.getElementById(i)};
function load(k,d){try{return JSON.parse(localStorage.getItem(k))||d}catch(e){return d}}
function save(k,v){try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}}
var cred=load('cred',null),favs=load('favs',[]),recent=load('recent',[]),count=load('count',{}),pos=load('pos',{});
var S=Object.assign({lang:0,view:0,filter:0,thumb:1,ua:0,fmt:0,resume:1,adult:0},load('set',{}));
var tab='home',cache={},items=[],page=0,view=S.view,filter=S.filter,cur=null,back=null,playing=null,title='',shown=[];
var L={'Accueil':['Home','الرئيسية'],'Direct':['Live','مباشر'],'Films':['Movies','أفلام'],'Séries':['Series','مسلسلات'],'Favoris':['Favorites','المفضلة'],'Profil':['Profile','الملف'],'Paramètres':['Settings','الإعدادات'],'Rechercher':['Search','بحث'],'Vue':['View','العرض'],'Filtre':['Filter','تصفية'],'Par catégorie':['By category','حسب الفئة'],'Derniers ajoutés':['Recently added','المضافة مؤخرا'],'Meilleures notes':['Top rated','الأعلى تقييما'],'Par année':['By year','حسب السنة'],'Ordre A → Z':['A → Z','أ → ي'],'Plus anciens':['Oldest first','الأقدم'],'Récemment regardés':['Recently watched','شوهد مؤخرا'],'Derniers ajouts':['Latest additions','آخر الإضافات'],'Arabe':['Arabic','عربي'],'Regarder':['Watch','مشاهدة'],'Retour':['Back','رجوع'],'Page suivante':['Next page','التالي'],'Page précédente':['Previous page','السابق'],'Aucun contenu':['No content','لا يوجد محتوى'],'Chargement…':['Loading…','جار التحميل']};
function tr(s){return S.lang&&L[s]?L[s][S.lang==='en'?0:1]:s}
var LANG={fr:0,en:'en',ar:'ar'};
function api(action,extra){var u=cred.url+'/player_api.php?username='+encodeURIComponent(cred.u)+'&password='+encodeURIComponent(cred.p)+(action?'&action='+action:'')+(extra||'');
return new Promise(function(ok,ko){var x=new XMLHttpRequest();x.open('GET',u);x.timeout=60000;x.onload=function(){try{ok(JSON.parse(x.responseText))}catch(e){ko(e)}};x.onerror=x.ontimeout=ko;x.send()})}
var ADULT=/xxx|adult|porn|18\s*\+|\+\s*18|erotic|[ée]rotique|nsfw|\bsex[ey]?\b|للكبار/i,ARAB=/[\u0600-\u06FF]|(^|[^a-z])(ar|arab\w*|maghreb|alg[ée]ri\w*|maroc\w*|morocc\w*|tunis\w*|[ée]?gypt\w*|saudi\w*|gulf|liban\w*|syri\w*|iraq\w*|qatar|kuwait|libya\w*|yemen)([^a-z]|$)/i;
function get(t){if(cache[t])return Promise.resolve(cache[t]);var s=t==='movie'?'vod':t;
return Promise.all([api('get_'+s+'_categories'),api(t==='series'?'get_series':'get_'+s+'_streams')]).then(function(r){var names={};r[0].forEach(function(c){names[c.category_id]=c.category_name});
return cache[t]=r[1].map(function(o){var y=/(19|20)\d\d/.exec(o.releaseDate||o.releasedate||o.year||'')||/[(\[]((19|20)\d\d)[)\]]/.exec(o.name)||/[\s-]((19|20)\d\d)\s*$/.exec(o.name);
return{id:t==='series'?o.series_id:o.stream_id,name:o.name||'',img:o.cover||o.stream_icon||'',cat:names[o.category_id]||'Autres',ext:o.container_extension||'mp4',type:t,rating:+o.rating||0,added:+o.added||+o.last_modified||0,year:y?+(y[1].length>2?y[1]:y[0]):0}})})}
function ok(i){return !S.adult||!ADULT.test(i.cat||'')}
function by(k){return function(a,b){return b[k]-a[k]}}
function el(cls,text,act,parent){var d=document.createElement('div');d.className=cls;d.textContent=text||'';d.onclick=act;(parent||$('grid')).appendChild(d);return d}
function focus(e){if(!e)return;if(cur)cur.classList.remove('on');cur=e;e.classList.add('on');if(e.parentNode.id!=='tabs')e.scrollIntoView({block:'nearest'})}
function first(){focus($('grid').querySelector('.f')||$('tabs').querySelector('.f'))}
function clear(){var g=$('grid');g.textContent='';g.scrollTop=0;g.className=(view?'titles ':'')+['s','m','l'][S.thumb]}
function note(t){clear();el('text',tr(t))}
function tabs(){var t=$('tabs');t.textContent='';
[['home','Accueil'],['live','Direct'],['movie','Films'],['series','Séries'],['fav','Favoris'],['profile','Profil'],['set','Paramètres']].forEach(function(a){el('f',tr(a[1]),function(){open(a[0])},t)});
var q=document.createElement('input');q.className='f';q.id='search';q.placeholder=tr('Rechercher');q.onchange=search;t.appendChild(q);
el('f',tr('Vue'),function(){view=1-view;draw()},t);
el('f',tr('Filtre'),filters,t)}
function open(t){tab=t;back=null;$('cats').textContent='';note('Chargement…');view=S.view;filter=S.filter;
var fail=function(){note('Chargement impossible. Validez l’onglet pour réessayer.')};
if(t==='home')return Promise.all([get('live'),get('movie'),get('series')]).then(function(r){if(tab===t)home(r)}).catch(fail);
if(t==='fav')return list(favs.filter(ok));if(t==='profile')return profile();if(t==='set')return settings();
get(t).then(function(all){if(tab!==t)return;all=all.filter(ok);var c=$('cats'),names=[];c.textContent='';
function cat(n,l){el('f',tr(n),function(){title=n;list(sort(l))},c)}
var rec=recent.filter(function(r){return r.item.type===t}).map(function(r){return r.item});cat('Récemment regardés',rec);
if(t!=='live'){cat('Derniers ajouts',all.slice().sort(by('added')).slice(0,100));cat('Arabe',all.filter(function(i){return ARAB.test(i.cat)}))}
all.forEach(function(i){if(names.indexOf(i.cat)<0)names.push(i.cat)});
names.forEach(function(n){cat(n,all.filter(function(i){return i.cat===n}))});
list(sort(names.length?all.filter(function(i){return i.cat===names[0]}):[]))}).catch(fail)}
function sort(l){l=l.slice();if(filter==1)l.sort(by('added'));if(filter==2)l.sort(by('rating'));if(filter==3)l.sort(by('year'));
if(filter==4)l.sort(function(a,b){return a.name.localeCompare(b.name)});if(filter==5)l.sort(function(a,b){return (a.year||9999)-(b.year||9999)});return l}
var F=['Par catégorie','Derniers ajoutés','Meilleures notes','Par année','Ordre A → Z','Plus anciens'];
function filters(){if(!cache[tab])return;clear();F.forEach(function(n,k){if(tab!=='live'||k===0||k===4)el('f row',(k==filter?'✓ ':'')+tr(n),function(){filter=k;list(sort(cache[tab].filter(ok)));first()})});back=function(){draw()};first()}
function search(){var q=$('search').value.trim().toLowerCase();if(!q)return;note('Chargement…');var types=cache[tab]?[tab]:['live','movie','series'];
Promise.all(types.map(get)).then(function(r){list([].concat.apply([],r).filter(function(i){return ok(i)&&i.name.toLowerCase().indexOf(q)>=0}));back=function(){open(tab)};first()}).catch(function(){note('Recherche impossible')})}
function list(l){items=l;page=0;draw()}
function card(i,act,sub){var c=el('f card','',act||function(){detail(i)});c.item=i;var m=document.createElement('img');if(i.img)m.src=i.img;m.onerror=function(){m.style.visibility='hidden'};c.appendChild(m);
c.appendChild(document.createTextNode((i.rating?'★'+i.rating.toFixed(1)+' ':'')+i.name+(sub?' · '+sub:i.year?' ('+i.year+')':'')))}
function draw(){clear();back=null;shown=items.slice(page*60,page*60+60);if(!shown.length)return note('Aucun contenu');
if(page)el('f row',tr('Page précédente'),function(){page--;draw();first()});var y=null;
shown.forEach(function(i){if(filter==3&&i.year!==y){y=i.year;el('text',y||'Année inconnue')}card(i)});
if((page+1)*60<items.length)el('f row',tr('Page suivante'),function(){page++;draw();first()})}
function home(r){clear();shown=[];
function row(n,l,resume){if(!l.length)return;el('text',tr(n));l.forEach(function(x){if(resume)card(x.item,function(){play(x.item,x.urls,x.key,x.label)},x.label!==x.item.name?x.label:'');else card(x)})}
var top=r[0].filter(ok).filter(function(i){return count[i.id]}).sort(function(a,b){return count[b.id]-count[a.id]});
shown=(top.length?top:r[0].filter(ok)).slice(0,7);row('Direct',shown);row('Récemment regardés',recent.filter(function(x){return ok(x.item)}).slice(0,7),1);
[['Films',r[1]],['Séries',r[2]]].forEach(function(a){row(a[0],a[1].filter(ok).sort(by('added')).slice(0,7))});first()}
function b64(s){try{return decodeURIComponent(escape(atob(s)))}catch(e){return s}}
function stream(k,id,ext){return cred.url+'/'+k+'/'+encodeURIComponent(cred.u)+'/'+encodeURIComponent(cred.p)+'/'+id+'.'+ext}
function watch(i){if(i.type==='live'){var u=[stream('live',i.id,'m3u8'),stream('live',i.id,'ts')];if(S.fmt)u.reverse();return play(i,u)}play(i,[stream('movie',i.id,i.ext)],'movie:'+i.id)}
function detail(i){var keep=shown,from=tab;note('Chargement…');back=function(){if(from==='home')open('home');else{draw();first()}};
var a=i.type==='movie'?api('get_vod_info','&vod_id='+i.id):i.type==='series'?api('get_series_info','&series_id='+i.id):api('get_short_epg','&stream_id='+i.id+'&limit=5');
function head(){clear();el('f row',tr('Retour'),back);el('text',i.name+(i.rating?'   ★'+i.rating:''));if(i.type!=='series')el('f row','▶ '+tr('Regarder'),function(){watch(i)});
el('f row',(isFav(i)>=0?'♥ ':'♡ ')+tr('Favoris'),function(){favorite(i);this.textContent=(isFav(i)>=0?'♥ ':'♡ ')+tr('Favoris')})}
a.then(function(r){head();var n=r.info||{};
if(i.type==='live')el('text',(r.epg_listings||[]).map(function(e){return new Date(e.start_timestamp*1000).toTimeString().slice(0,5)+'  '+b64(e.title)}).join('\n'));
else el('text',[n.genre,n.releasedate||n.releaseDate,n.duration,n.director&&'Réalisateur : '+n.director,(n.cast||n.actors)&&'Avec : '+(n.cast||n.actors),n.plot].filter(Boolean).join('\n'));
var eps=[];Object.keys(r.episodes||{}).forEach(function(s){r.episodes[s].forEach(function(e){eps.push({u:[stream('series',e.id,e.container_extension||'mp4')],k:'ep:'+e.id,n:'S'+s+' E'+e.episode_num+' '+(e.title||'')})})});
eps.forEach(function(e,x){el('f row',e.n,function(){play(i,e.u,e.k,e.n,eps,x)})});first()}).catch(function(){head();el('text','Infos indisponibles');first()});shown=keep}
function isFav(i){return favs.findIndex(function(f){return f.id===i.id&&f.type===i.type})}
function favorite(i){var k=isFav(i);if(k<0)favs.push(i);else favs.splice(k,1);save('favs',favs)}
function profile(){api().then(function(r){if(tab!=='profile')return;var u=r.user_info;clear();el('text',['Serveur : '+cred.url,'Utilisateur : '+cred.u,'Statut : '+u.status,'Expire le : '+(+u.exp_date?new Date(u.exp_date*1000).toLocaleDateString('fr-FR'):'Illimité'),'Connexions : '+u.active_cons+'/'+u.max_connections].join('\n'));
el('f row','Se déconnecter',function(){localStorage.clear();location.reload()});first()}).catch(function(){note('Profil indisponible')})}
function settings(){clear();
function opt(n,k,v){var keys=k==='lang'?[0,'en','ar']:v.map(function(x,j){return j});el('f row',n+' : '+v[keys.indexOf(S[k])],function(){S[k]=keys[(keys.indexOf(S[k])+1)%keys.length];save('set',S);var at=[].indexOf.call($('grid').children,this);tabs();view=S.view;settings();focus($('grid').children[at])})}
opt('Langue','lang',['Français','English','العربية']);opt('Vue par défaut','view',['Vignettes','Titres seuls']);opt('Filtre par défaut','filter',F);opt('Taille des vignettes','thumb',['Petite','Normale','Grande']);
opt('User-Agent','ua',['VLC','Chrome']);opt('Format du direct','fmt',['HLS','MPEG-TS']);opt('Reprise automatique','resume',['Non','Oui']);opt('Masquer les catégories adultes','adult',['Non','Oui']);
el('f row','Actualiser le catalogue',function(){cache={};open('home')});el('f row','Modifier le serveur',function(){show('login')});
[['Effacer l’historique',function(){recent=[];count={};pos={};save('recent',recent);save('count',count);save('pos',pos)}],['Vider les favoris',function(){favs=[];save('favs',favs)}]].forEach(function(a){var armed;el('f row',a[0],function(){if(armed){a[1]();this.textContent='Fait'}else{armed=1;this.textContent='Confirmer : '+a[0]+' ?'}})});
el('text','NOVA+ TV 1.1')}
function show(id){['login','main'].forEach(function(s){$(s).classList.toggle('hide',s!==id)});if(id==='login')focus($('url'))}
function connect(){var old=cred;cred={url:$('url').value.trim().replace(/\/+$/,''),u:$('user').value.trim(),p:$('pass').value.trim()};if(!/^https?:\/\//i.test(cred.url))cred.url='http://'+cred.url;$('msg').textContent='Connexion…';
api().then(function(r){if(+r.user_info.auth!==1)throw 0;if(old&&(old.url!==cred.url||old.u!==cred.u)){favs=[];recent=[];pos={};count={};save('favs',favs);save('recent',recent);save('pos',pos);save('count',count)}save('cred',cred);cache={};$('msg').textContent='';show('main');tabs();open('home')}).catch(function(){cred=old;$('msg').textContent='Connexion impossible : vérifiez l’URL et les identifiants.'})}
var av=window.webapis&&webapis.avplay,timer,aspect=0;
function osd(t,keep){clearTimeout(timer);$('osd').textContent=t;$('osd').classList.remove('hide');if(!keep)timer=setTimeout(function(){$('osd').classList.add('hide')},5000)}
function hint(){var p=playing;osd(p.label+'   |   OK pause · Haut favori · Bas options'+(p.eps||p.item.type==='live'?' · CH+/- suivant':''))}
function play(item,urls,key,label,eps,x){remember();playing={item:item,urls:urls,key:key,label:label||item.name,eps:eps,x:x,n:0,list:shown};
recent=recent.filter(function(r){return r.item.id!==item.id||r.item.type!==item.type});recent.unshift({item:item,urls:urls,key:key,label:label||item.name});recent=recent.slice(0,20);save('recent',recent);
if(item.type==='live'){count[item.id]=(count[item.id]||0)+1;save('count',count)}$('main').classList.add('hide');$('player').classList.remove('hide');start()}
function halt(){$('sub').textContent='';try{av.stop();av.close()}catch(e){}}
function start(){var p=playing;if(!av)return osd('Lecture disponible uniquement sur la TV',true);
function fail(){if(playing!==p)return;if(++p.n<p.urls.length)return start();if(p.item.type==='live'&&(p.tries=(p.tries||0)+1)<4){p.n=0;osd('Reconnexion…',true);setTimeout(function(){if(playing===p)start()},2500)}else osd('Lecture impossible. Appuyez sur Retour.',true)}
osd(tr('Chargement…')+' '+p.label,true);
try{halt();av.open(p.urls[p.n]);av.setDisplayRect(0,0,1920,1080);av.setStreamingProperty('USER_AGENT',S.ua?'Mozilla/5.0 Chrome/120.0':'VLC/3.0.20 LibVLC/3.0.20');
av.setListener({onerror:fail,onsubtitlechange:function(d,t){$('sub').textContent=p.subs?t:''},onstreamcompleted:function(){if(p.item.type==='live')return start();delete pos[p.key];p.key=null;if(!step(1))stop()}});
av.prepareAsync(function(){if(playing!==p)return;if(S.resume&&p.key&&pos[p.key])av.seekTo(pos[p.key]);av.play();hint()},fail)}catch(e){fail()}}
function remember(){if(av&&playing&&playing.key)try{var t=av.getCurrentTime();if(t>0){pos[playing.key]=t;save('pos',pos)}}catch(e){}}
function stop(){remember();playing=null;if(av)halt();$('player').classList.add('hide');$('osd').classList.add('hide');$('main').classList.remove('hide')}
function step(d){var p=playing;if(p.eps){var e=p.eps[p.x+d];if(e){play(p.item,e.u,e.k,e.n,p.eps,p.x+d);return 1}}else if(p.item.type==='live'){var l=p.list,k=l.findIndex(function(i){return i.id===p.item.id});if(k>=0){shown=l;watch(l[(k+d+l.length)%l.length]);return 1}}return 0}
var menu=null,mi=0;
function options(){var p=playing,m=[];try{av.getTotalTrackInfo().forEach(function(t){if(t.type!=='AUDIO'&&t.type!=='TEXT')return;var lang='';try{var j=JSON.parse(t.extra_info);lang=j.language||j.track_lang||''}catch(e){}
m.push([(t.type==='AUDIO'?'Audio ':'Sous-titres ')+(lang||t.index),function(){av.setSelectTrack(t.type,t.index);if(t.type==='TEXT'){p.subs=1;av.setSilentSubtitle(false)}}])})}catch(e){}
m.push(['Sous-titres désactivés',function(){p.subs=0;$('sub').textContent='';av.setSilentSubtitle(true)}]);
m.push(['Format d’image',function(){aspect=(aspect+1)%3;av.setDisplayMethod('PLAYER_DISPLAY_MODE_'+['LETTER_BOX','FULL_SCREEN','AUTO_ASPECT_RATIO'][aspect])}]);menu=m;mi=0;paint()}
function paint(){osd('◀ '+menu[mi][0]+' ▶   (OK)',true)}
function playerKey(k){var p=playing,live=p.item.type==='live';
if(menu){if(k===37||k===39){mi=(mi+(k===39?1:-1)+menu.length)%menu.length;paint()}else if(k===13){try{menu[mi][1]();menu=null;hint()}catch(e){menu=null;osd('Option indisponible')}}else if(k===10009||k===40){menu=null;hint()}return}
if(k===10009||k===413)return stop();if(k===38){favorite(p.item);return osd(isFav(p.item)<0?'Retiré des favoris':'Ajouté aux favoris')}
if(!av)return;if(k===427)return step(1);if(k===428)return step(-1);
try{if(k===40)options();else if(k===13||k===10252||k===415||k===19){if(av.getState()==='PLAYING'){av.pause();osd('Pause',true)}else{av.play();hint()}}
else if(!live&&(k===37||k===412)){av.jumpBackward(10000);osd('-10 s')}else if(!live&&(k===39||k===417)){av.jumpForward(10000);osd('+10 s')}}catch(e){}}
function move(dx,dy){var all=[].filter.call(document.querySelectorAll('.f'),function(e){return e.offsetParent});if(!cur||!cur.offsetParent)return focus(all[0]);
var a=cur.getBoundingClientRect(),best=null,score=1e9;all.forEach(function(e){var b=e.getBoundingClientRect(),x=(b.left+b.right-a.left-a.right)/2,y=(b.top+b.bottom-a.top-a.bottom)/2,f=x*dx+y*dy,s=f+Math.abs(dx?y:x)*3;if(e!==cur&&f>5&&s<score){score=s;best=e}});focus(best)}
document.addEventListener('keydown',function(ev){var k=ev.keyCode;if(playing){ev.preventDefault();return playerKey(k)}
var a=document.activeElement,typing=a.tagName==='INPUT';if(typing&&(k===13||k===65376||k===65385))return a.blur();if(typing&&(k===37||k===39))return;
var d={37:[-1,0],38:[0,-1],39:[1,0],40:[0,1]}[k];
if(d){ev.preventDefault();if(typing)a.blur();move(d[0],d[1])}else if(k===13&&cur){ev.preventDefault();if(cur.tagName==='INPUT')cur.focus();else cur.click()}
else if(k===403&&cur&&cur.item)favorite(cur.item);
else if(k===10009){if(back){var b=back;back=null;b();first()}else if(tab!=='home'){open('home');focus($('tabs').firstChild)}else if(window.tizen)tizen.application.getCurrentApplication().exit()}});
document.addEventListener('visibilitychange',function(){if(!av||!playing)return;try{if(document.hidden){remember();av.suspend()}else av.restore()}catch(e){}});
setInterval(remember,10000);
['MediaPlayPause','MediaPlay','MediaPause','MediaStop','MediaRewind','MediaFastForward','ChannelUp','ChannelDown','ColorF0Red'].forEach(function(n){try{tizen.tvinputdevice.registerKey(n)}catch(e){}});
$('go').onclick=connect;
if(cred){show('main');tabs();open('home');focus($('tabs').firstChild)}else show('login');
