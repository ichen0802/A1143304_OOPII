package splitmate;
import java.io.*;
import java.util.*;
import java.math.*;

/** 共用資料模型與整數金額結算；Client、Server 使用相同類別。 */
public final class Model {
 public record User(String id,String name,String token) implements Serializable {}
 public record Member(String id,String name,boolean active) implements Serializable {public String toString(){return name+(active?"":"（已退出）");}}
 public record Expense(String id,String title,long amount,String payer,String category,String date,String note,String mode,Map<String,Long> splits) implements Serializable {}
 public record Payment(String id,String from,String to,long amount,String date) implements Serializable {}
 public record Group(String id,String name,String code,String owner,List<Member> members,List<Expense> expenses,List<Payment> payments) implements Serializable {
  public String toString(){return name;}
  public String nameOf(String uid){return members.stream().filter(m->m.id.equals(uid)).map(Member::name).findFirst().orElse("未知成員");}
  public long total(){return expenses.stream().mapToLong(Expense::amount).sum();}
 }
 public record Balance(String id,String name,long paid,long share,long sent,long received,long net) implements Serializable {}
 public record Transfer(String from,String to,long amount) implements Serializable {}
 public record Request(String id,String op,String group,Map<String,String> args,Expense expense,Transfer transfer) implements Serializable {}
 public record Reply(String id,boolean ok,String message,String uid,String token,String name,List<Group> groups) implements Serializable {}
 public static String uuid(){return UUID.randomUUID().toString();}
 public static long cents(String s){try {long v=new BigDecimal(s.trim()).setScale(2,RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();if(v<0||v>100_000_000_00L)throw new Exception();return v;}catch(Exception e){throw new IllegalArgumentException("請輸入有效金額（最多兩位小數，單筆上限一億元）");}}
 public static String money(long n){return "NT$"+String.format(Locale.US,"%,.2f",BigDecimal.valueOf(n,2));}
 public static String decimal(long n){return BigDecimal.valueOf(n,2).toPlainString();}
 public static Map<String,Long> equal(long n,List<String> ids){if(ids.isEmpty())throw new IllegalArgumentException("至少選擇一位分攤成員");Map<String,Long> m=new LinkedHashMap<>();long q=n/ids.size(),r=n%ids.size();for(String id:ids)m.put(id,q+(r-->0?1:0));return m;}
 public static List<Balance> balances(Group g){List<Balance> b=new ArrayList<>();for(Member m:g.members){long paid=0,share=0,sent=0,received=0;for(Expense e:g.expenses){if(e.payer.equals(m.id))paid+=e.amount;share+=e.splits.getOrDefault(m.id,0L);}for(Payment p:g.payments){if(p.from.equals(m.id))sent+=p.amount;if(p.to.equals(m.id))received+=p.amount;}b.add(new Balance(m.id,m.name,paid,share,sent,received,paid-share+sent-received));}return b;}
 /** 先將所有支出互抵，再配對最大應收與最大應付；不宣稱全域最少筆數。 */
 public static List<Transfer> transfers(Group g){Map<String,Long> n=new LinkedHashMap<>();for(Balance b:balances(g))n.put(b.id,b.net);List<Transfer> out=new ArrayList<>();while(true){String d=null,c=null;long lo=0,hi=0;for(var e:n.entrySet()){if(e.getValue()<lo){lo=e.getValue();d=e.getKey();}if(e.getValue()>hi){hi=e.getValue();c=e.getKey();}}if(d==null||c==null)break;long v=Math.min(-lo,hi);out.add(new Transfer(d,c,v));n.put(d,lo+v);n.put(c,hi-v);}return out;}
 public static ObjectInputFilter filter(){return info->{if(info.depth()>30||info.references()>200_000||info.arrayLength()>100_000)return ObjectInputFilter.Status.REJECTED;Class<?> c=info.serialClass();if(c==null)return ObjectInputFilter.Status.UNDECIDED;while(c.isArray())c=c.getComponentType();String n=c.getName();return c.isPrimitive()||n.startsWith("splitmate.Model$")||n.startsWith("java.lang.")||n.startsWith("java.util.")?ObjectInputFilter.Status.ALLOWED:ObjectInputFilter.Status.REJECTED;};}
}
