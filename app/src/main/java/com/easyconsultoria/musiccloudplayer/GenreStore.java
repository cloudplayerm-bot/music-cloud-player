package com.easyconsultoria.musiccloudplayer;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.widget.EditText;
import android.widget.Toast;
import org.json.*;
import java.io.File;
import java.text.Normalizer;
import java.util.*;

/**
 * Gênero musical por pasta/música.
 * Automático (sem chave paga, no aparelho): tag ID3 dos mp3 baixados,
 * dicionário local de artistas brasileiros e palavras no nome da pasta.
 * Manual sempre disponível e vence o automático. Tudo persistido.
 */
public class GenreStore {
    public static final String[] GENRES={
        "Forró","Sertanejo","MPB","Pagode","Samba","Rock","Pop","Gospel",
        "Funk","Eletrônico","Alternativo / Indie","Axé","Brega / Arrocha",
        "Rap / Hip Hop","Reggae","Jazz / Blues","Clássica","Infantil","Outro"
    };
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("genres",Context.MODE_PRIVATE);}

    /** Gêneros criados pelo usuário, salvos no aparelho. */
    public static List<String> customGenres(Context c){
        List<String> out=new ArrayList<>();
        try{
            JSONArray arr=new JSONArray(prefs(c).getString("custom_genres","[]"));
            for(int i=0;i<arr.length();i++){String v=arr.optString(i).trim(); if(!v.isEmpty()) out.add(v);}
        }catch(Exception ignored){}
        return out;
    }
    /** Lista completa: gêneros do app + criados pelo usuário, sem repetir. */
    public static List<String> allGenres(Context c){
        List<String> out=new ArrayList<>(Arrays.asList(GENRES));
        for(String v:customGenres(c)){
            boolean dup=false;
            for(String e:out) if(norm(e).equals(norm(v))) dup=true;
            if(!dup) out.add(v);
        }
        return out;
    }
    /** Cria (ou reaproveita) um gênero do usuário e devolve o nome salvo. */
    public static String addCustomGenre(Context c,String name){
        String v=name==null?"":name.trim().replaceAll("\\s+"," ");
        if(v.isEmpty()) return null;
        for(String e:allGenres(c)) if(norm(e).equals(norm(v))) return e;
        List<String> custom=customGenres(c); custom.add(v);
        prefs(c).edit().putString("custom_genres",new JSONArray(custom).toString()).apply();
        return v;
    }

    public static String norm(String s){
        if(s==null) return "";
        String n=Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").replaceAll("\\s+"," ").trim();
    }

    // ---------- dicionário local: artista -> gênero ----------
    private static final Map<String,String> ARTISTS=new LinkedHashMap<>();
    private static void put(String genre,String... names){for(String n:names)ARTISTS.put(norm(n),genre);}
    static{
        put("Forró","Calcinha Preta","Aviões do Forró","Xand Avião","Wesley Safadão","Limão com Mel",
            "Magníficos","Mastruz com Leite","Cavaleiros do Forró","Garota Safada","Forró Real",
            "Banda Moleca 100 Vergonha","Saia Rodada","Mala 100 Alça","Tarcísio do Acordeon",
            "João Gomes","Vitor Fernandes","Zé Vaqueiro","Nattan","Henry Freitas","Mari Fernandez",
            "Luiz Gonzaga","Dominguinhos","Falamansa","Rastapé","Bicho de Pé","Elba Ramalho",
            "Alceu Valença","Geraldo Azevedo","Petrúcio Amorim","Santanna","Flávio José","Dorgival Dantas",
            "Kátia Cilene","Batista Lima","Solteirões do Forró","Forró do Muído","Desejo de Menina",
            "Brasas do Forró","Cavalo de Pau","Arreio de Ouro","Painel de Controle","Tropykália",
            "Luan Estilizado","Jonas Esticado","Gustavo Mioto forró","Eric Land","Ávine Vinny",
            "Matheus Fernandes","Iguinho e Lulinha","Os Barões da Pisadinha","Barões da Pisadinha",
            "Pisadinha","Piseiro","Hungria forró","Gatinha Manhosa","Banda Gatinha Manhosa");
        put("Sertanejo","Jorge e Mateus","Henrique e Juliano","Zé Neto e Cristiano","Gusttavo Lima",
            "Marília Mendonça","Maiara e Maraisa","Simone e Simaria","Simone Mendes","Luan Santana",
            "Thiago e Graciano","Bruno e Marrone","Zezé Di Camargo e Luciano","Chitãozinho e Xororó",
            "Leonardo","Eduardo Costa","Cristiano Araújo","João Bosco e Vinícius","Fernando e Sorocaba",
            "Hugo e Guilherme","Israel e Rodolffo","Matheus e Kauan","Guilherme e Santiago",
            "Daniel","Rick e Renner","Milionário e José Rico","Trio Parada Dura","Gino e Geno",
            "Ana Castela","Boiadeira","Lauana Prado","Yasmin Santos","Murilo Huff","Felipe Araújo",
            "Gustavo Mioto","Vitinho Imperador","Diego e Victor Hugo","Clayton e Romário","VH e Alexandre");
        put("MPB","Caetano Veloso","Gilberto Gil","Chico Buarque","Maria Bethânia","Gal Costa",
            "Djavan","Milton Nascimento","Elis Regina","Tom Jobim","Vinicius de Moraes","João Gilberto",
            "Marisa Monte","Ana Carolina","Seu Jorge","Lenine","Zeca Baleiro","Chico César","Arnaldo Antunes",
            "Adriana Calcanhotto","Vanessa da Mata","Maria Gadú","Tiago Iorc","Anavitória","Vitor Kley",
            "Melim","Lagum","Jão MPB","Rubel","Cícero","Los Hermanos","Nando Reis","Skank MPB",
            "Os Paralamas do Sucesso","Legião Urbana MPB","Tim Maia","Jorge Ben Jor","Sandra de Sá",
            "Martinho da Vila MPB","Paulinho da Viola","Beth Carvalho","Alcione","Emílio Santiago",
            "Djavan","Ivan Lins","Guilherme Arantes","14 Bis","Roupa Nova","Fagner","Belchior",
            "Ednardo","Amelinha","Zé Ramalho","Raul Seixas","Novos Baianos","Secos e Molhados");
        put("Pagode","Thiaguinho","Péricles","Ferrugem","Dilsinho","Sorriso Maroto","Turma do Pagode",
            "Exaltasamba","Revelação","Grupo Revelação","Menos é Mais","Kamisa 10","Atitude 67",
            "Pixote","Só Pra Contrariar","Raça Negra","Alexandre Pires","Belo","P Sow","Katinguelê",
            "Art Popular","Negritude Júnior","Molejo","Fundo de Quintal pagode","Diogo Nogueira",
            "Mumuzinho","Tiee","Belo","Chrigor","Salgadinho","Grupo Pixote","Jeito Moleque",
            "Inimigos da HP","Bruno Cardoso","Suel","Vitinho","Gamação");
        put("Samba","Zeca Pagodinho","Martinho da Vila","Beth Carvalho","Alcione","Jorge Aragão",
            "Arlindo Cruz","Sombrinha","Almir Guineto","Fundo de Quintal","Demônios da Garoa",
            "Bezerra da Silva","Clara Nunes","Dona Ivone Lara","Paulinho da Viola","Nelson Cavaquinho",
            "Cartola","Adoniran Barbosa","Beth Carvalho","Monarco","Xande de Pilares","Dudu Nobre",
            "Maria Rita","Teresa Cristina","Roberta Sá","Fabiana Cozza","Leci Brandão");
        put("Rock","Legião Urbana","Capital Inicial","Titãs","Paralamas do Sucesso","Barão Vermelho",
            "Cazuza","Renato Russo","Engenheiros do Hawaii","Ira!","Ultraje a Rigor","Plebe Rude",
            "Biquíni Cavadão","Kid Abelha","Lulu Santos","Rita Lee","Os Mutantes","Sepultura",
            "Angra","Shaman","Kiko Loureiro","Charlie Brown Jr","Chorão","Detonautas","CPM 22",
            "NX Zero","Fresno","Hateen","Dead Fish","Raimundos","Mamonas Assassinas","Skank",
            "Jota Quest","Cássia Eller","Pitty","O Rappa","Planet Hemp","Natiruts rock","Metallica",
            "Iron Maiden","AC DC","Guns N Roses","Led Zeppelin","Pink Floyd","Queen","The Beatles",
            "Rolling Stones","Nirvana","Pearl Jam","Red Hot Chili Peppers","Linkin Park","Coldplay rock",
            "Imagine Dragons","Bon Jovi","Aerosmith","Scorpions","Deep Purple","Black Sabbath","Ozzy Osbourne");
        put("Pop","Anitta","Ludmilla pop","Ivete Sangalo pop","Claudia Leitte pop","Manu Gavassi",
            "Giulia Be","Jão","Luísa Sonza","Pabllo Vittar","Gloria Groove","Pedro Sampaio pop",
            "Léo Santana pop","Wesley Safadão pop","Sandy e Junior","Sandy","Junior Lima","KLB",
            "Rouge","Bro'z","Restart","Cine","Hevo84","Taylor Swift","Ariana Grande","Billie Eilish",
            "Dua Lipa","Ed Sheeran","Justin Bieber","Shawn Mendes","Bruno Mars","Adele","Shakira",
            "Beyoncé","Rihanna","Lady Gaga","Katy Perry","Miley Cyrus","Selena Gomez","Demi Lovato",
            "Harry Styles","One Direction","Backstreet Boys","NSYNC","Michael Jackson","Madonna","Britney Spears");
        put("Gospel","Aline Barros","Fernandinho","Gabriela Rocha","Isadora Pompeo","Thalles Roberto",
            "Anderson Freire","Bruna Karla","Damares","Eyshila","Cassiane","Shirley Carvalhaes",
            "Lauriete","Rose Nascimento","Midian Lima","Sarah Farias","Kemilly Santos","Maria Marçal",
            "Hillsong","Diante do Trono","Ministério de Louvor","Comunidade da Graça","Renascer Praise",
            "Toque no Altar","Trazendo a Arca","David Quinlan","Nívea Soares","Ana Paula Valadão",
            "Priscilla Alcantara gospel","Julliany Souza","Theo Rubia","Samuel Messias","Eli Soares",
            "Ton Carfi","Paulo César Baruk","Soraya Moraes","Regis Danese","Ludmila Ferber");
        put("Funk","MC Kevin","MC Livinho","MC Hariel","MC Ryan SP","MC Daniel","MC Cabelinho",
            "MC Poze do Rodo","MC Maneirinho","MC Don Juan","MC Pedrinho","MC PH","MC IG","MC Davi",
            "MC Brinquedo","MC Loma","MC Melody","MC Mirella","MC Rebecca","MC Carol","Tati Quebra Barraco",
            "Valesca Popozuda","Anitta funk","Ludmilla funk","Pedro Sampaio","DJ Rennan da Penha",
            "Dennis DJ","DJ Marlboro","Furacão 2000","MC Leozinho","MC Marcinho","MC Sapão",
            "MC Catra","MC Guimê","MC Lon","MC Daleste","MC Rodolfinho","Mc Kevinho","MC Fioti");
        put("Eletrônico","Alok","Vintage Culture","KVSH","Cat Dealers","Chemical Surf","Liu",
            "Bruno Martini","Dennis DJ eletrônico","Pedro Sampaio eletrônico","David Guetta","Calvin Harris",
            "Avicii","Martin Garrix","Tiësto","Armin van Buuren","Hardwell","Dimitri Vegas","Alan Walker",
            "Marshmello","The Chainsmokers","Kygo","Zedd","Skrillex","Diplo","Major Lazer","Daft Punk",
            "Deadmau5","Swedish House Mafia","Bob Sinclar","Haddaway","Corona","Gala","Culture Beat");
        put("Alternativo / Indie","Los Hermanos alternativo","Terno Rei","Boogarins","Bala Desejo",
            "Rubel alternativo","Cícero alternativo","Tim Bernardes","O Terno","Maglore","Vanguart",
            "Apanhador Só","Duda Beat","Luedji Luna","Xênia França","Liniker","Majur","Urias",
            "FBC","BaianaSystem","ÀTTØØXXÁ","Russo Passapusso","Edgar","Tássia Reis","Emicida alternativo",
            "Arctic Monkeys","The Strokes","Tame Impala","Radiohead","The National","Bon Iver",
            "Fleet Foxes","Vampire Weekend","Lana Del Rey","Lorde","Florence and the Machine",
            "Hozier","Cigarettes After Sex","The Neighbourhood","Wallows","Clairo","Boygenius");
        put("Axé","Ivete Sangalo","Claudia Leitte","Bell Marques","Chiclete com Banana","Asa de Águia",
            "Durval Lelys","Netinho","Daniela Mercury","Margareth Menezes","Timbalada","Olodum",
            "É o Tchan","Companhia do Pagode","Terra Samba","Psirico","Parangolé","Léo Santana",
            "Harmonia do Samba","Xanddy Harmonia","Banda Eva","Saulo Fernandes","Jammil","Ara Ketu",
            "Babado Novo","Tomate","Rafa e Pipo Marques","Filhos de Jorge","Àttooxxá axé");
        put("Brega / Arrocha","Pablo","Silvanno Salles","Nadson O Ferinha","Unha Pintada","Devinho Novaes",
            "Klessinha","Tayrone","Marcos e Belutti arrocha","Tierry","Roberto Carlos brega","Odair José",
            "Amado Batista","Wando","Reginaldo Rossi","Genival Santos","Fernando Mendes","José Augusto",
            "Márcio Greyck","Diana","Lindomar Castilho","Evaldo Braga","Bartô Galeno","Jane e Herondy",
            "Márcio Mendes","Trio Los Angeles","Conde Só Brega","Banda Sentimentos","Banda Labaredas",
            "Companhia do Calypso","Calypso","Joelma","Banda Calypso","Limão com Mel brega","Mano Walter arrocha");
        put("Rap / Hip Hop","Hungria Hip Hop","Emicida","Criolo","Racionais MC's","Mano Brown","Edi Rock",
            "KL Jay","Ice Blue","Sabotage","MV Bill","Gabriel O Pensador","Projota","Rashid","Flora Matos",
            "Djonga","BK","Baco Exu do Blues","Filipe Ret","Orochi","Xamã","L7nnon","Matuê","Teto",
            "Wiu","Veigh","Kayblack","MC Cabelinho rap","Poze rap","Sidoka","Dfideliz","Jovem Dex",
            "Eminem","Jay-Z","Kanye West","Drake","Kendrick Lamar","Travis Scott","Post Malone",
            "50 Cent","Snoop Dogg","Tupac","Notorious BIG","Lil Wayne","Cardi B","Nicki Minaj");
        put("Reggae","Natiruts","Cidade Negra","Bob Marley","Peter Tosh","Jimmy Cliff","Alpha Blondy",
            "Maneva","Planta e Raiz","Chimarruts","Maskavo","Tribo de Jah","Edson Gomes","Sine Calmon",
            "Armandinho","Dazaranha","Onze 20","Vibrações","Adão Negro","Ponto de Equilíbrio","SOJA",
            "Groundation","Steel Pulse","UB40","Shaggy","Sean Paul reggae");
        put("Jazz / Blues","Miles Davis","John Coltrane","Louis Armstrong","Ella Fitzgerald","Billie Holiday",
            "Nina Simone","Duke Ellington","Charlie Parker","Thelonious Monk","Dave Brubeck","Herbie Hancock",
            "B.B. King","Muddy Waters","Howlin Wolf","Robert Johnson","Stevie Ray Vaughan","Eric Clapton blues",
            "Hermeto Pascoal","Egberto Gismonti","Yamandu Costa","Hamilton de Holanda","Toquinho jazz");
        put("Clássica","Beethoven","Mozart","Bach","Chopin","Vivaldi","Tchaikovsky","Brahms","Schubert",
            "Handel","Haydn","Debussy","Ravel","Liszt","Verdi","Puccini","Heitor Villa-Lobos","Villa-Lobos");
        put("Infantil","Galinha Pintadinha","Mundo Bita","Palavra Cantada","Xuxa","Patati Patatá",
            "Balão Mágico","Trem da Alegria","Eliana","Angélica infantil","Mara Maravilha","Bolofofos",
            "Cocomelon","Baby Shark","3 Palavrinhas","Aline Barros infantil","Cristina Mel infantil");
    }
    private static final Map<String,String> KEYWORDS=new LinkedHashMap<>();
    static{
        String[][] kw={
            {"forro","Forró"},{"pisadinha","Forró"},{"piseiro","Forró"},{"vaquejada","Forró"},{"xote","Forró"},{"baiao","Forró"},
            {"sertanejo","Sertanejo"},{"modao","Sertanejo"},{"universitario","Sertanejo"},{"agro","Sertanejo"},
            {"mpb","MPB"},{"bossa nova","MPB"},{"musica popular brasileira","MPB"},
            {"pagode","Pagode"},{"samba","Samba"},{"roda de samba","Samba"},
            {"rock","Rock"},{"metal","Rock"},{"punk","Rock"},{"hardcore","Rock"},{"grunge","Rock"},
            {"pop","Pop"},{"gospel","Gospel"},{"louvor","Gospel"},{"adoracao","Gospel"},{"worship","Gospel"},{"hinos","Gospel"},
            {"funk","Funk"},{"baile funk","Funk"},{"mandelao","Funk"},
            {"eletronico","Eletrônico"},{"eletronica","Eletrônico"},{"house","Eletrônico"},{"techno","Eletrônico"},{"trance","Eletrônico"},{"edm","Eletrônico"},{"dj","Eletrônico"},
            {"alternativo","Alternativo / Indie"},{"indie","Alternativo / Indie"},{"alternativa","Alternativo / Indie"},
            {"axe","Axé"},{"carnaval","Axé"},{"micareta","Axé"},
            {"brega","Brega / Arrocha"},{"arrocha","Brega / Arrocha"},{"sofrencia","Brega / Arrocha"},{"calypso","Brega / Arrocha"},
            {"rap","Rap / Hip Hop"},{"hip hop","Rap / Hip Hop"},{"trap","Rap / Hip Hop"},{"boom bap","Rap / Hip Hop"},
            {"reggae","Reggae"},{"dub","Reggae"},
            {"jazz","Jazz / Blues"},{"blues","Jazz / Blues"},
            {"classica","Clássica"},{"sinfonia","Clássica"},{"orquestra","Clássica"},
            {"infantil","Infantil"},{"criancas","Infantil"},{"kids","Infantil"}
        };
        for(String[] e:kw) KEYWORDS.put(e[0],e[1]);
    }

    /** Classifica por nome (artista conhecido ou palavra-chave). Null se não reconhecer. */
    public static String classifyName(String name){
        String n=" "+norm(name)+" ";
        if(n.trim().isEmpty()) return null;
        String best=null; int bestLen=0;
        for(Map.Entry<String,String> e:ARTISTS.entrySet()){
            String a=e.getKey();
            if(a.length()>=3&&n.contains(" "+a+" ")&&a.length()>bestLen){best=e.getValue();bestLen=a.length();}
        }
        if(best!=null) return best;
        for(Map.Entry<String,String> e:KEYWORDS.entrySet())
            if(n.contains(" "+e.getKey()+" ")||n.contains(" "+e.getKey())) return e.getValue();
        return null;
    }

    /** Gênero da tag ID3 de um arquivo local, traduzido. Null se não houver. */
    public static String id3Genre(File f){
        if(f==null||!f.exists()) return null;
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(f.getAbsolutePath());
            String g=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE);
            String artist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            String albumArtist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST);
            // Artista conhecido vence a tag: a tag genérica "Brazilian Music"
            // classificava Calcinha Preta errado em vez de Forró.
            String byArtist=classifyName(artist);
            if(byArtist==null) byArtist=classifyName(albumArtist);
            if(byArtist!=null) return byArtist;
            return mapId3(g);
        }catch(Exception e){ return null; }
        finally{ try{r.release();}catch(Exception ignored){} }
    }
    private static String mapId3(String g){
        if(g==null||g.trim().isEmpty()) return null;
        String t=g.trim();
        // ID3v1 numérico: "(17)" ou "17"
        String digits=t.replaceAll("[^0-9]","");
        if(t.matches("\\(?\\d+\\)?")&&!digits.isEmpty()){
            int code=Integer.parseInt(digits);
            String[] table={"Blues","Rock","Country","Dance","Disco","Funk","Rap / Hip Hop","Reggae","Rock",
                "Jazz / Blues","Metal","Alternativo / Indie","Alternativo / Indie","Eletrônico","Pop","R&B",
                "Rap / Hip Hop","Rock","Eletrônico","Rock","Alternativo / Indie","Ska","Death Metal","Pranks",
                "Eletrônico","Euro-Techno","Ambient","Trip-Hop","Vocal","Jazz / Blues","Fusion","Trance",
                "Clássica","Instrumental","Acid","House","Game","Sound Clip","Gospel","Noise","Alternativo / Indie",
                "Bass","Soul","Punk","Space","Meditative","Instrumental Pop","Instrumental Rock","Ethnic",
                "Gothic","Darkwave","Techno-Industrial","Eletrônico","Pop-Folk","Eurodance","Dream","Southern Rock",
                "Comedy","Cult","Gangsta Rap","Top 40","Christian Rap","Pop/Funk","Jungle","Native American",
                "Cabaret","New Wave","Psychedelic","Rave","Showtunes","Trailer","Lo-Fi","Tribal","Acid Punk",
                "Acid Jazz","Polka","Retro","Musical","Rock & Roll","Hard Rock"};
            if(code<table.length){
                String v=table[code];
                if(v.equals("Blues")) return "Jazz / Blues";
                if(v.equals("Country")) return "Sertanejo";
                if(v.equals("Metal")||v.equals("Death Metal")||v.equals("Hard Rock")) return "Rock";
                if(v.equals("Dance")||v.equals("Disco")||v.equals("House")||v.equals("Trance")) return "Eletrônico";
                if(v.equals("Soul")||v.equals("R&B")||v.equals("Funk")) return v.equals("Funk")?"Funk":"Pop";
                if(v.equals("Gospel")||v.equals("Christian Rap")) return "Gospel";
                if(Arrays.asList(GENRES).contains(v)) return v;
                return null;
            }
            return null;
        }
        String byName=classifyName(t);
        if(byName!=null) return byName;
        String n=norm(t);
        // gêneros genéricos de tag não classificam nada
        if(n.contains("brazilian")||n.equals("world")||n.contains("world music")||n.equals("latin")||n.equals("other")||n.equals("unknown")) return null;
        if(n.contains("forro")) return "Forró";
        if(n.contains("sertanejo")||n.contains("country")) return "Sertanejo";
        if(n.contains("pagode")) return "Pagode";
        if(n.contains("samba")) return "Samba";
        if(n.contains("gospel")||n.contains("christian")||n.contains("worship")) return "Gospel";
        if(n.contains("hip hop")||n.contains("rap")||n.contains("trap")) return "Rap / Hip Hop";
        if(n.contains("electronic")||n.contains("dance")||n.contains("house")) return "Eletrônico";
        if(n.contains("alternative")||n.contains("indie")) return "Alternativo / Indie";
        if(n.contains("rock")||n.contains("metal")||n.contains("punk")) return "Rock";
        if(n.contains("jazz")||n.contains("blues")) return "Jazz / Blues";
        if(n.contains("classical")) return "Clássica";
        if(n.contains("pop")) return "Pop";
        if(n.contains("funk")) return "Funk";
        if(n.contains("reggae")) return "Reggae";
        // gênero livre da tag, capitalizado, se for curto
        if(t.length()<=24) return t.substring(0,1).toUpperCase(Locale.ROOT)+t.substring(1);
        return null;
    }

    // ---------- persistência ----------
    private static String key(Track t){return (t.folder?"folder_":"track_")+t.id;}
    public static String manual(Context c,Track t){
        String v=prefs(c).getString("manual_"+key(t),null);
        return v==null||v.isEmpty()?null:v;
    }
    public static String auto(Context c,Track t){
        String v=prefs(c).getString("auto_"+key(t),null);
        return v==null||v.isEmpty()?null:v;
    }
    public static String genre(Context c,Track t){
        String m=manual(c,t); if(m!=null) return m;
        // artista conhecido (ex.: Calcinha Preta -> Forró) corrige automático
        // antigo errado salvo por versões anteriores (ex.: "Brazilian Music")
        String known=classifyName(t.name);
        if(known!=null) return known;
        String a=auto(c,t);
        if(a!=null&&mapId3(a)!=null) return a;
        if(a!=null&&known==null&&!norm(a).contains("brazilian")) return a;
        if(t.genre!=null&&!t.genre.isEmpty()&&!norm(t.genre).contains("brazilian")) return t.genre;
        return classifyName(t.name);
    }
    public static void setManual(Context c,Track t,String genre){
        SharedPreferences.Editor e=prefs(c).edit();
        if(genre==null||genre.trim().isEmpty()) e.remove("manual_"+key(t));
        else e.putString("manual_"+key(t),addCustomGenre(c,genre));
        e.apply();
        t.genre=genre(c,t);
        register(c,t,t.genre);
    }
    public static void setAuto(Context c,Track t,String genre){
        if(genre==null||genre.trim().isEmpty()) return;
        prefs(c).edit().putString("auto_"+key(t),genre.trim()).apply();
        if(manual(c,t)==null) t.genre=genre.trim();
        register(c,t,genre(c,t));
    }

    /** Registro de itens classificados, para a navegação por gênero. */
    public static synchronized void register(Context c,Track t,String genre){
        if(t==null||t.id==null||genre==null||genre.trim().isEmpty()) return;
        if(!t.folder&&!t.isPlayableAudio()) return; // documento/script não entra em gêneros
        try{
            JSONArray arr=new JSONArray(prefs(c).getString("registry","[]"));
            JSONArray next=new JSONArray();
            for(int i=0;i<arr.length();i++){
                JSONObject o=arr.optJSONObject(i);
                if(o!=null&&!t.id.equals(o.optString("id"))) next.put(o);
            }
            JSONObject o=new JSONObject();
            o.put("id",t.id); o.put("name",t.name); o.put("subtitle",t.subtitle);
            o.put("uri",t.uri); o.put("folder",t.folder); o.put("genre",genre.trim());
            next.put(o);
            prefs(c).edit().putString("registry",next.toString()).apply();
        }catch(Exception ignored){}
    }
    public static List<Track> registry(Context c){
        List<Track> out=new ArrayList<>();
        try{
            JSONArray arr=new JSONArray(prefs(c).getString("registry","[]"));
            for(int i=0;i<arr.length();i++){
                JSONObject o=arr.optJSONObject(i); if(o==null) continue;
                Track t=new Track(o.optString("id"),o.optString("name"),o.optString("subtitle"),o.optString("uri"));
                t.folder=o.optBoolean("folder"); t.genre=o.optString("genre");
                if(!t.folder&&!t.isPlayableAudio()) continue; // limpa registro inválido antigo
                String g=genre(c,t); t.genre=g;
                if(t.genre!=null) out.add(t);
            }
        }catch(Exception ignored){}
        return out;
    }

    /**
     * Classifica a pasta aberta e suas músicas.
     * Ordem: manual > ID3 dos baixados > artista/palavra no nome da pasta > votação dos nomes das músicas.
     * cacheDir: pasta de downloads (para ler ID3). Pode ser null.
     */
    public static String classifyFolder(Context c,String folderId,String folderName,List<Track> items,File cacheDir){
        Track folderTrack=new Track(folderId,folderName,"Pasta",""); folderTrack.folder=true;
        List<Track> songs=new ArrayList<>();
        for(Track t:items) if(t.isPlayableAudio()) songs.add(t);

        String folderGenre=manual(c,folderTrack);
        if(folderGenre==null){
            // votação ID3 dos arquivos já baixados
            Map<String,Integer> votes=new HashMap<>();
            if(cacheDir!=null) for(Track t:songs){
                File f=new File(cacheDir,safeName(t.name));
                String g=id3Genre(f);
                if(g!=null) votes.merge(g,3,Integer::sum);
            }
            String byFolder=classifyName(folderName);
            if(byFolder!=null) votes.merge(byFolder,2,Integer::sum);
            for(Track t:songs){
                String g=classifyName(t.name);
                if(g!=null) votes.merge(g,1,Integer::sum);
            }
            folderGenre=topVote(votes);
            if(folderGenre!=null) setAuto(c,folderTrack,folderGenre);
        }else{
            folderTrack.genre=folderGenre; register(c,folderTrack,folderGenre);
        }
        // subpastas listadas: classifica pelo nome
        for(Track t:items) if(t.folder){
            String g=genre(c,t);
            if(g!=null){ t.genre=g; register(c,t,g); }
        }
        // músicas: manual > ID3 baixado > nome > gênero da pasta
        for(Track t:songs){
            String g=manual(c,t);
            if(g==null&&cacheDir!=null) g=id3Genre(new File(cacheDir,safeName(t.name)));
            if(g==null) g=classifyName(t.name);
            if(g==null) g=folderGenre;
            if(g!=null) setAuto(c,t,g);
            t.genre=genre(c,t);
        }
        return folderGenre;
    }
    /** Reclassifica uma música baixada (ID3) — chamar ao concluir download. */
    public static String classifyDownloaded(Context c,Track t,File file){
        String g=manual(c,t);
        if(g==null) g=id3Genre(file);
        if(g==null) g=classifyName(t.name);
        if(g!=null) setAuto(c,t,g);
        t.genre=genre(c,t);
        return t.genre;
    }
    private static String topVote(Map<String,Integer> votes){
        String best=null; int bestN=0;
        for(Map.Entry<String,Integer> e:votes.entrySet())
            if(e.getValue()>bestN){bestN=e.getValue();best=e.getKey();}
        return best;
    }
    public static String safeName(String name){
        return (name==null?"musica.mp3":name).replaceAll("[\\\\/:*?\"<>|]","_");
    }

    /**
     * Seletor manual de gênero: busca, lista do app + gêneros criados
     * pelo usuário, criar novo gênero e aplicar na hora, voltar ao automático.
     */
    public static void showPicker(Activity act,Track t,Runnable onDone){
        String current=genre(act,t);
        float d=act.getResources().getDisplayMetrics().density;
        int pad=(int)(18*d);
        android.widget.LinearLayout root=new android.widget.LinearLayout(act);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding(pad,pad/2,pad,0);
        root.setBackgroundColor(0xFF121212);

        android.widget.TextView sub=new android.widget.TextView(act);
        sub.setText(current!=null?"Atual: ♪ "+current:"O app não identificou o gênero. Escolha ou crie um:");
        sub.setTextColor(0xFFB3B3B3); sub.setTextSize(13);
        root.addView(sub);

        android.widget.EditText search=new android.widget.EditText(act);
        search.setHint("Buscar gênero…"); search.setSingleLine(true);
        search.setTextColor(0xFFFFFFFF); search.setHintTextColor(0xFF727272);
        root.addView(search);

        android.widget.ListView list=new android.widget.ListView(act);
        list.setDividerHeight(0);
        root.addView(list,new android.widget.LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,(int)(300*d)));

        List<String> all=allGenres(act);
        List<String> shown=new ArrayList<>(all);
        android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<String>(
            act,android.R.layout.simple_list_item_1,shown){
            @Override public android.view.View getView(int pos,android.view.View cv,android.view.ViewGroup parent){
                android.widget.TextView tv=(android.widget.TextView)super.getView(pos,cv,parent);
                String v=shown.get(pos);
                boolean sel=v.equals(current);
                tv.setText((sel?"✓ ♪ ":"♪ ")+v);
                tv.setTextColor(sel?0xFF1ED760:0xFFFFFFFF);
                tv.setTextSize(16);
                tv.setPadding(pad,(int)(12*d),pad,(int)(12*d));
                return tv;
            }
        };
        list.setAdapter(adapter);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){
                shown.clear();
                String q=norm(s.toString());
                for(String v:all) if(q.isEmpty()||norm(v).contains(q)) shown.add(v);
                adapter.notifyDataSetChanged();
            }
            public void afterTextChanged(android.text.Editable s){}
        });

        android.widget.TextView createLabel=new android.widget.TextView(act);
        createLabel.setText("Não achou? Crie um gênero novo:");
        createLabel.setTextColor(0xFFB3B3B3); createLabel.setTextSize(13);
        createLabel.setPadding(0,(int)(10*d),0,0);
        root.addView(createLabel);
        android.widget.LinearLayout createRow=new android.widget.LinearLayout(act);
        createRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        createRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.EditText newGenre=new android.widget.EditText(act);
        newGenre.setHint("Ex.: Forró das antigas"); newGenre.setSingleLine(true);
        newGenre.setTextColor(0xFFFFFFFF); newGenre.setHintTextColor(0xFF727272);
        createRow.addView(newGenre,new android.widget.LinearLayout.LayoutParams(
            0,android.view.ViewGroup.LayoutParams.WRAP_CONTENT,1f));
        android.widget.Button btnCreate=new android.widget.Button(act);
        btnCreate.setText("Criar e aplicar");
        btnCreate.setTextColor(0xFF000000);
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF1ED760); bg.setCornerRadius(24*d);
        btnCreate.setBackground(bg);
        createRow.addView(btnCreate);
        root.addView(createRow);

        androidx.appcompat.app.AlertDialog dialog=new androidx.appcompat.app.AlertDialog.Builder(act)
            .setTitle("Gênero de \""+t.displayName()+"\"")
            .setView(root)
            .setNegativeButton("Cancelar",null)
            .create();
        list.setOnItemClickListener((parent,view,pos,id)->{
            setManual(act,t,shown.get(pos)); toast(act,t);
            dialog.dismiss(); if(onDone!=null)onDone.run();
        });
        btnCreate.setOnClickListener(v->{
            String vname=newGenre.getText().toString().trim();
            if(vname.isEmpty()){
                Toast.makeText(act,"Digite o nome do novo gênero",Toast.LENGTH_SHORT).show(); return;
            }
            String saved=addCustomGenre(act,vname);
            setManual(act,t,saved); toast(act,t);
            dialog.dismiss(); if(onDone!=null)onDone.run();
        });
        if(manual(act,t)!=null){
            android.widget.Button btnAuto=new android.widget.Button(act);
            btnAuto.setText("↺ Voltar ao gênero automático");
            btnAuto.setTextColor(0xFF1ED760);
            btnAuto.setBackgroundColor(0x00000000);
            btnAuto.setOnClickListener(v->{
                setManual(act,t,null);
                String gg=classifyName(t.name);
                if(gg!=null) setAuto(act,t,gg); else t.genre=null;
                Toast.makeText(act,"Gênero automático"+(t.genre!=null?": "+t.genre:""),Toast.LENGTH_SHORT).show();
                dialog.dismiss(); if(onDone!=null)onDone.run();
            });
            root.addView(btnAuto);
        }
        dialog.show();
    }
    private static void toast(Context c,Track t){
        Toast.makeText(c,"♪ "+t.displayName()+" → "+t.genre,Toast.LENGTH_SHORT).show();
    }
}
