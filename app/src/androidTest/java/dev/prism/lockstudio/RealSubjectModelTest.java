package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Opt-in hardware check: stage a private photo as cache/subject-fixture.png first. */
@RunWith(AndroidJUnit4.class)
public class RealSubjectModelTest {
    @Test public void realModelSelectsForegroundWithoutChangingSavedPhoto() throws Exception {
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File fixture=new File(c.getCacheDir(),"subject-fixture.png");
        assumeTrue("A private photo fixture is required",fixture.isFile());
        Bitmap photo=PhotoStore.load(fixture);assertNotNull(photo);
        CountDownLatch done=new CountDownLatch(1);
        AtomicReference<SubjectMaskSession> holder=new AtomicReference<>();
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                SubjectMaskSession session=new SubjectMaskSession(c,photo,null);holder.set(session);
                session.changed=()->{if(!session.busy)done.countDown();};session.autoSubject();
            });
            assertTrue("Subject model timed out",done.await(120,TimeUnit.SECONDS));
            SubjectMaskSession session=holder.get();
            assertTrue(session.status,session.status.startsWith("Subjects selected"));
            int foreground=0,background=0;
            for(byte a:session.alpha()){if((a&255)>200)foreground++;if((a&255)<30)background++;}
            assertTrue("Expected a distinct subject",foreground>100 && background>100);
            PhotoStore.save(new File(c.getCacheDir(),"subject-result.png"),session.mask);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{if(holder.get()!=null)holder.get().dispose();});
        }
    }
}
