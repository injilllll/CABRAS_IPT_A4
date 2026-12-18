package com.hcdc.ecomp;

import android.os.Bundle;
import android.widget.*;
import android.view.Gravity;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Locale;

/** Local scripted support conversation. No messages are sent externally. */
public class SupportActivity extends AppCompatActivity {
    private final ArrayList<String> messages=new ArrayList<>();
    private LinearLayout body;
    private EditText input;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        if(saved!=null){ArrayList<String> restored=saved.getStringArrayList("messages");if(restored!=null)messages.addAll(restored);}
        body=XmlViews.mount(this,R.layout.activity_store,R.layout.page_message,"Ecomp Support");body.removeAllViews();
        LinearLayout header=(LinearLayout)findViewById(R.id.screenTitle).getParent();ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.logo2);logo.setContentDescription("Ecomp logo");logo.setScaleType(ImageView.ScaleType.FIT_CENTER);header.addView(logo,1,new LinearLayout.LayoutParams(ShopUi.dp(this,44),ShopUi.dp(this,44)));
        ShopUi.header(this,R.drawable.ic_more_vert,"Chat options",()->new androidx.appcompat.app.AlertDialog.Builder(this).setItems(new String[]{"About this chat","Clear conversation"},(d,n)->{if(n==0)AppDialogs.message(this,R.layout.dialog_message,"Ecomp Support","Welcome to Ecomp Support. Choose a suggested question or type your message for assistance.");else{messages.clear();welcome();renderMessages();}}).show());
        if(messages.isEmpty())welcome();renderMessages();
        LinearLayout footer=ShopUi.footer(this);input=new EditText(this);input.setHint("Type a message");input.setContentDescription("Message to Ecomp Support");input.setMaxLines(4);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});footer.addView(input);ShopUi.stretch(input);
        if(saved!=null)input.setText(saved.getString("draft",""));
        ShopUi.iconButton(footer,R.drawable.ic_send,"Send message",()->send(input.getText().toString())).setContentDescription("Send message");
    }
    private void welcome(){messages.add("S:Hi! I'm Ecomp's support assistant. Choose a question below or type a message.");}
    private void send(String value){String message=value.trim();if(message.isEmpty())return;messages.add("U:"+message);messages.add("S:"+reply(message));if(input!=null)input.setText("");renderMessages();body.post(()->{android.view.View v=body;while(v.getParent() instanceof android.view.View){v=(android.view.View)v.getParent();if(v instanceof ScrollView){((ScrollView)v).fullScroll(ScrollView.FOCUS_DOWN);break;}}});}
    private String reply(String message){String q=message.toLowerCase(Locale.ROOT);
        if(q.contains("cancel"))return "Open Profile → My Orders, choose your pending order, then tap Cancel order. A used voucher becomes available again after cancellation.";
        if(q.contains("voucher")||q.contains("discount"))return "Apply ECOMP500 at checkout for ₱500 off a product subtotal of at least ₱5,000. It is available once per account and restored after cancellation.";
        if(q.contains("delivery")||q.contains("payment")||q.contains("cod"))return "Checkout uses Cash on Delivery with a ₱125 delivery fee. Pay the exact amount in cash when your order arrives.";
        if(q.contains("address"))return "Open Profile → Saved Addresses to save your recipient name, phone, country, region, city and street address. Checkout can reuse these details.";
        if(q.contains("order"))return "Open Profile → My Orders to see your saved orders, items, totals and status. Tap an order to see all its details.";
        return "I can help with orders, cancellations, delivery, vouchers and saved addresses. Try one of the suggested questions. Choose a topic above for more information.";
    }
    private void renderMessages(){body.removeAllViews();ShopUi.text(body,"Ecomp customer support",13,false);
        for(String message:messages){boolean user=message.startsWith("U:");TextView bubble=ShopUi.text(body,(user?"You\n":"Ecomp Support\n")+message.substring(2),16,false);bubble.setPadding(20,16,20,16);ShopUi.surface(bubble,user?0xffd8edf9:0xffeef2f7);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(user?32:0,8,user?0:32,8);bubble.setLayoutParams(p);bubble.setGravity(user?Gravity.END:Gravity.START);}
        for(String question:new String[]{"Where are my orders?","How do I cancel an order?","How do vouchers work?","Delivery and payment","How do I save my address?"})ShopUi.button(body,question,()->send(question));
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putStringArrayList("messages",messages);out.putString("draft",input.getText().toString());super.onSaveInstanceState(out);}
}
