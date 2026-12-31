package au.itemtracker.app;

import android.app.*; import android.content.*; import android.database.Cursor; import android.database.sqlite.SQLiteDatabase;
import android.graphics.*; import android.net.Uri; import android.os.Bundle; import android.provider.MediaStore;
import android.text.*; import android.util.TypedValue; import android.view.*; import android.widget.*;
import java.io.*; import java.text.SimpleDateFormat; import java.util.*;

public class MainActivity extends Activity {
  static final String NEW="+ Add new…", ALL="All locations", PICK="Select…";
  // Dropdown starter options: edit these
  static final String[] ITEMS={"Camera body","Lens","Battery","Charger","Memory card","Tripod","Flash","Microphone","Cable"};
  static final String[] PLACES={"Camera bag","Study","Garage","Office shelf","Storage box"};
  static class Row { long id,ts; String item,desc,loc,photo,store; }

  private SQLiteDatabase db;
  private final List<Row> all=new ArrayList<Row>(), shown=new ArrayList<Row>();
  private LinearLayout body; private TextView title,empty; private BaseAdapter adapter;
  private EditText search,desc,newItem,newLoc; private Spinner filter,item,loc;
  private boolean inForm; private Row editing; private Uri shot; private int slot;
  private final String[] photos=new String[2]; private final ImageView[] previews=new ImageView[2];

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    db=openOrCreateDatabase("items.db",MODE_PRIVATE,null);
    db.execSQL("CREATE TABLE IF NOT EXISTS items(id INTEGER PRIMARY KEY,ts INTEGER,item TEXT,descr TEXT,loc TEXT,photo TEXT,store TEXT)");
    LinearLayout root=col(); root.setBackgroundColor(0xFF8E24AA);
    title=text("",20); title.setTextColor(Color.WHITE); title.setPadding(dp(16),dp(16),dp(16),dp(16));
    body=col(); TypedValue bg=new TypedValue(); getTheme().resolveAttribute(android.R.attr.colorBackground,bg,true); body.setBackgroundColor(bg.data);
    root.addView(title); root.addView(body,new LinearLayout.LayoutParams(-1,0,1)); setContentView(root);
    root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener(){
      public WindowInsets onApplyWindowInsets(View v,WindowInsets w){
        Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
        v.setPadding(i.left,i.top,i.right,i.bottom); return WindowInsets.CONSUMED; }});
    showList();
  }

  // ---------- data ----------
  private void load(){
    all.clear();
    Cursor c=db.rawQuery("SELECT * FROM items ORDER BY ts DESC",null);
    while(c.moveToNext()){ Row r=new Row(); r.id=c.getLong(0); r.ts=c.getLong(1); r.item=c.getString(2); r.desc=c.getString(3); r.loc=c.getString(4); r.photo=c.getString(5); r.store=c.getString(6); all.add(r); }
    c.close();
  }
  private void cleanup(){ // remove photo files no saved item uses
    Set<String> used=new HashSet<String>(); for(Row r:all){used.add(r.photo);used.add(r.store);}
    for(File f:getFilesDir().listFiles()) if(f.getName().endsWith(".jpg")&&!used.contains(f.getPath())) f.delete();
  }

  // ---------- list screen ----------
  private void showList(){
    inForm=false; load(); cleanup(); title.setText("Item Tracker"); body.removeAllViews();
    search=input("Search items");
    search.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){}
      public void onTextChanged(CharSequence s,int a,int b,int c){refresh();}
      public void afterTextChanged(Editable e){} });
    List<String> places=new ArrayList<String>(); places.add(ALL);
    for(Row r:all) if(!places.contains(r.loc)) places.add(r.loc);
    filter=spinner(places); onSelect(filter,new Runnable(){public void run(){refresh();}});
    empty=text(all.isEmpty()?"Nothing logged yet. Tap “Add item” to start.":"No items match.",16);
    empty.setPadding(dp(16),dp(16),dp(16),dp(16));
    adapter=new BaseAdapter(){
      public int getCount(){return shown.size();}
      public Object getItem(int i){return shown.get(i);}
      public long getItemId(int i){return shown.get(i).id;}
      public View getView(int i,View old,ViewGroup p){return card(shown.get(i));} };
    ListView list=new ListView(this); list.setAdapter(adapter);
    list.setOnItemClickListener(new AdapterView.OnItemClickListener(){
      public void onItemClick(AdapterView<?> a,View v,int i,long id){showForm(shown.get(i));}});
    body.addView(search); body.addView(filter); body.addView(empty);
    body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
    body.addView(button("Add item",new Runnable(){public void run(){showForm(null);}}));
    refresh();
  }
  private void refresh(){
    String q=search.getText().toString().toLowerCase(), f=(String)filter.getSelectedItem();
    shown.clear();
    for(Row r:all) if((f==null||ALL.equals(f)||r.loc.equals(f))&&(r.item+" "+r.desc+" "+r.loc).toLowerCase().contains(q)) shown.add(r);
    adapter.notifyDataSetChanged(); empty.setVisibility(shown.isEmpty()?View.VISIBLE:View.GONE);
  }
  private View card(Row r){
    LinearLayout row=new LinearLayout(this); row.setPadding(dp(12),dp(10),dp(12),dp(10));
    ImageView img=new ImageView(this); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
    BitmapFactory.Options o=new BitmapFactory.Options(); o.inSampleSize=8;
    img.setImageBitmap(BitmapFactory.decodeFile(r.photo,o));
    row.addView(img,new LinearLayout.LayoutParams(dp(64),dp(64)));
    TextView t=text(r.item+"\n"+r.loc+(r.desc.isEmpty()?"":"\n"+r.desc)+"\n"+when(r.ts),15);
    t.setPadding(dp(12),0,0,0); row.addView(t); return row;
  }

  // ---------- form screen ----------
  private void showForm(Row r){
    inForm=true; editing=r; photos[0]=r==null?null:r.photo; photos[1]=r==null?null:r.store;
    title.setText("Camera Items Storage Form"); body.removeAllViews();
    LinearLayout form=col(); form.setPadding(dp(12),0,dp(12),dp(12));
    ScrollView scroll=new ScrollView(this); scroll.addView(form);
    body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    EditText ts=input(""); ts.setText(when(r==null?System.currentTimeMillis():r.ts)); ts.setEnabled(false);
    newItem=input("New item name"); newLoc=input("New location name"); desc=input("");
    if(r!=null) desc.setText(r.desc);
    item=choice(ITEMS,true,newItem,r==null?null:r.item); loc=choice(PLACES,false,newLoc,r==null?null:r.loc);
    label(form,"Timestamp *",ts); label(form,"Item *",item); form.addView(newItem);
    label(form,"Description",desc); label(form,"Location *",loc); form.addView(newLoc);
    photoField(form,0,"Photo *"); photoField(form,1,"Storage Photo");
    if(r!=null) form.addView(button("Delete item",new Runnable(){public void run(){confirmDelete();}}));
    LinearLayout bar=new LinearLayout(this);
    bar.addView(button("Cancel",new Runnable(){public void run(){showList();}}),new LinearLayout.LayoutParams(0,-2,1));
    bar.addView(button("Save",new Runnable(){public void run(){save();}}),new LinearLayout.LayoutParams(0,-2,1));
    body.addView(bar);
  }
  private Spinner choice(String[] defaults,boolean isItem,final EditText other,String current){
    Set<String> set=new TreeSet<String>(Arrays.asList(defaults)); for(Row r:all) set.add(isItem?r.item:r.loc);
    List<String> v=new ArrayList<String>(set); v.add(0,PICK); v.add(NEW);
    final Spinner s=spinner(v); if(current!=null) s.setSelection(v.indexOf(current));
    other.setVisibility(View.GONE);
    onSelect(s,new Runnable(){public void run(){other.setVisibility(NEW.equals(s.getSelectedItem())?View.VISIBLE:View.GONE);}});
    return s;
  }
  private void photoField(LinearLayout form,final int i,String name){
    previews[i]=new ImageView(this); previews[i].setAdjustViewBounds(true); previews[i].setMaxHeight(dp(220));
    if(photos[i]!=null) previews[i].setImageBitmap(BitmapFactory.decodeFile(photos[i]));
    label(form,name,button("📷 Take or choose photo",new Runnable(){public void run(){pick(i);}}));
    form.addView(previews[i]);
  }
  private void pick(int i){
    slot=i; shot=null;
    Intent chooser=Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),"Add photo");
    try{
      ContentValues cv=new ContentValues(); cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
      shot=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
      Intent cam=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,shot);
      cam.setClipData(ClipData.newRawUri("",shot));
      cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
      chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS,new Intent[]{cam});
    }catch(Exception e){ shot=null; }
    startActivityForResult(chooser,1);
  }
  @Override protected void onActivityResult(int q,int result,Intent data){
    if(result==RESULT_OK&&inForm) try{
      Uri src=data!=null&&data.getData()!=null?data.getData():shot;
      Bitmap bm=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),src),new ImageDecoder.OnHeaderDecodedListener(){
        public void onHeaderDecoded(ImageDecoder d,ImageDecoder.ImageInfo info,ImageDecoder.Source s){
          int w=info.getSize().getWidth(), h=info.getSize().getHeight(); float k=Math.min(1f,1400f/Math.max(w,h));
          d.setTargetSize(Math.round(w*k),Math.round(h*k)); d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); }});
      File f=new File(getFilesDir(),System.currentTimeMillis()+".jpg");
      FileOutputStream out=new FileOutputStream(f); bm.compress(Bitmap.CompressFormat.JPEG,82,out); out.close();
      photos[slot]=f.getPath(); previews[slot].setImageBitmap(bm);
    }catch(Exception e){ toast("That photo couldn’t be read. Try another."); }
    if(shot!=null) getContentResolver().delete(shot,null,null);
    shot=null;
  }
  private String value(Spinner s,EditText other){
    String v=(String)s.getSelectedItem(); return NEW.equals(v)?other.getText().toString().trim():PICK.equals(v)?"":v;
  }
  private void save(){
    String it=value(item,newItem), lc=value(loc,newLoc);
    List<String> miss=new ArrayList<String>();
    if(it.isEmpty())miss.add("Item"); if(lc.isEmpty())miss.add("Location"); if(photos[0]==null)miss.add("Photo");
    if(!miss.isEmpty()){ toast("Still needed: "+TextUtils.join(", ",miss)); return; }
    ContentValues v=new ContentValues(); v.put("ts",System.currentTimeMillis()); v.put("item",it); v.put("loc",lc);
    v.put("descr",desc.getText().toString().trim()); v.put("photo",photos[0]); v.put("store",photos[1]);
    boolean ok=editing==null?db.insert("items",null,v)!=-1:db.update("items",v,"id="+editing.id,null)==1;
    if(ok) showList(); else toast("Not saved. Try again.");
  }
  private void confirmDelete(){
    new AlertDialog.Builder(this).setMessage("Delete this item?").setNegativeButton("Keep",null)
      .setPositiveButton("Delete",new DialogInterface.OnClickListener(){
        public void onClick(DialogInterface d,int w){ db.delete("items","id="+editing.id,null); showList(); }}).show();
  }
  @Override public void onBackPressed(){ if(inForm) showList(); else super.onBackPressed(); }

  // ---------- view helpers ----------
  private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
  private LinearLayout col(){LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;}
  private TextView text(String s,float sp){TextView t=new TextView(this); t.setText(s); t.setTextSize(sp); return t;}
  private EditText input(String hint){EditText e=new EditText(this); e.setHint(hint); e.setMinHeight(dp(48)); return e;}
  private Button button(String s,final Runnable r){
    Button b=new Button(this); b.setText(s); b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){r.run();}}); return b; }
  private Spinner spinner(List<String> values){
    Spinner s=new Spinner(this); ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values);
    a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); s.setAdapter(a); s.setMinimumHeight(dp(48)); return s; }
  private void onSelect(Spinner s,final Runnable r){
    s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
      public void onItemSelected(AdapterView<?> a,View v,int i,long id){r.run();}
      public void onNothingSelected(AdapterView<?> a){} }); }
  private void label(LinearLayout form,String s,View field){TextView t=text(s,15); t.setPadding(0,dp(16),0,0); form.addView(t); form.addView(field);}
  private String when(long t){return new SimpleDateFormat("d MMM yyyy 'at' HH:mm",Locale.getDefault()).format(new Date(t));}
  private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
