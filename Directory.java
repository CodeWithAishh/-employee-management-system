import com.sun.net.httpserver.*;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Local directory application. Run with java Directory.java from the project root. */
public class Directory {
    static final Path db = Path.of("data/employees.tsv");
    static final List<String> fields = List.of("id","name","email","department","role","status");
    static final Map<String,List<String>> people = new LinkedHashMap<>();

    public static void main(String[] args) throws IOException {
        Files.createDirectories(db.getParent());
        for (String line : Files.readAllLines(Files.exists(db) ? db : Path.of("sample.tsv"))) {
            List<String> row = List.of(line.split("\t",-1));
            if (row.size()!=fields.size()) throw new IOException("Invalid directory row");
            people.put(row.get(0),row);
        }
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",8081),0);
        server.createContext("/",Directory::handle);
        server.start();
        System.out.println("Open http://127.0.0.1:8081");
    }

    static void send(HttpExchange x,int code,String type,String text) throws IOException {
        byte[] bytes=text.getBytes(UTF_8);
        x.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.sendResponseHeaders(code,bytes.length);
        try(var stream=x.getResponseBody()){ stream.write(bytes); }
    }

    static List<String> validate(HttpExchange x,String id) throws IOException {
        var data=new HashMap<String,String>();
        byte[] body=x.getRequestBody().readNBytes(8193);
        if(body.length>8192) throw new IllegalArgumentException();
        for(String pair:new String(body,UTF_8).split("&")){
            String[] item=pair.split("=",2);
            if(item.length==2) data.put(item[0],URLDecoder.decode(item[1],UTF_8).strip());
        }
        var row=new ArrayList<String>();
        row.add(id);
        for(String key:fields.subList(1,fields.size())){
            String value=data.getOrDefault(key,"");
            if(value.isBlank() || value.length()>100 || value.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException();
            row.add(value);
        }
        if(!row.get(2).matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") ||
           !Set.of("Active","On leave","Inactive").contains(row.get(5))) throw new IllegalArgumentException();
        return row;
    }

    static String quote(String s){
        return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";
    }
    static String json(List<String> row){
        var obj=new StringJoiner(",","{","}");
        for(int i=0;i<fields.size();i++) obj.add(quote(fields.get(i))+":"+quote(row.get(i)));
        return obj.toString();
    }

    static synchronized void handle(HttpExchange x) throws IOException {
        String path=x.getRequestURI().getPath(), method=x.getRequestMethod();
        String plain="text/plain", base="/api/employees";
        if(!Set.of("127.0.0.1:8081","localhost:8081").contains(x.getRequestHeaders().getFirst("Host"))){
            send(x,403,plain,"Invalid host"); return;
        }
        if(method.equals("GET") && path.equals("/")){
            send(x,200,"text/html",Files.readString(Path.of("index.html"))); return;
        }
        if(method.equals("GET") && path.equals(base)){
            var list=new StringJoiner(",","[","]");
            people.values().forEach(row->list.add(json(row)));
            send(x,200,"application/json",list.toString()); return;
        }
        if(!"1".equals(x.getRequestHeaders().getFirst("X-Directory"))){
            send(x,403,plain,"Use the directory interface"); return;
        }
        boolean create=method.equals("POST") && path.equals(base);
        String id=create ? UUID.randomUUID().toString() :
            path.startsWith(base+"/") ? path.substring(base.length()+1) : "";
        if(!create && !people.containsKey(id)){send(x,404,plain,"Employee not found"); return;}
        var next=new LinkedHashMap<>(people);
        if(method.equals("DELETE")) next.remove(id);
        else if(create || method.equals("PUT")){
            List<String> row;
            try { row=validate(x,id); }
            catch(IllegalArgumentException e){send(x,400,plain,"Check all fields and the email address.");return;}
            for(var old:people.values()){
                if(!old.get(0).equals(id) && old.get(2).equalsIgnoreCase(row.get(2))){
                    send(x,409,plain,"This email already belongs to another employee.");return;
                }
            }
            next.put(id,row);
        } else {send(x,405,plain,"Unsupported method");return;}
        // Update memory only after the replacement file has been written successfully.
        try {
            Path temp=db.resolveSibling("employees.tmp");
            Files.write(temp,next.values().stream().map(r->String.join("\t",r)).toList());
            Files.move(temp,db,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException e){send(x,500,plain,"Could not save the directory.");return;}
        people.clear();
        people.putAll(next);
        send(x,create?201:200,plain,"Saved");
    }
}
