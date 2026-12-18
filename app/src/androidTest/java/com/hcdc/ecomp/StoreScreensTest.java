package com.hcdc.ecomp;
import android.content.Intent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class StoreScreensTest {
 @Test public void allScreensLaunchAndRecreate(){
  String[] pages={"Log In","Create account","Product details","Shopping","Shopping bag","Wishlist","Edit profile","Saved Addresses"};
  for(String page:pages){Intent intent=new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(),StoreActivity.class).putExtra("page",page);
   try(ActivityScenario<StoreActivity> scenario=ActivityScenario.launch(intent)){scenario.onActivity(a->{assertNotNull(a.body);assertTrue(a.body.getChildCount()>0);});scenario.recreate();}
  }
 }
 @Test public void helpAndDiscountsLaunch(){try(ActivityScenario<HelpActivity> help=ActivityScenario.launch(HelpActivity.class)){help.recreate();help.onActivity(a -> {assertEquals("How can we help you?", ((android.widget.TextView)a.findViewById(R.id.textHelpTitle)).getText().toString());assertTrue(a.findViewById(R.id.superButtonChat).performClick());});}try(ActivityScenario<DiscountsActivity> discounts=ActivityScenario.launch(DiscountsActivity.class)){discounts.recreate();discounts.onActivity(a -> {assertEquals("ECOMP500", ((android.widget.TextView)a.findViewById(R.id.textVoucherCode1)).getText().toString());assertTrue(a.findViewById(R.id.superButtonCopyVoucher).performClick());});}}
 @Test public void homeAndProfileLaunch(){try(ActivityScenario<MainActivity> s=ActivityScenario.launch(MainActivity.class)){s.onActivity(a->assertNotNull(a.findViewById(R.id.glass)));}try(ActivityScenario<ProfileActivity> s=ActivityScenario.launch(ProfileActivity.class)){s.recreate();}}
}
