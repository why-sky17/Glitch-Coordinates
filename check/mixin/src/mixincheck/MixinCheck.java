package mixincheck;

import java.lang.reflect.Method;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/** Runs inside real Fabric Loader (KnotClient, no window): loads the font class and checks every handler landed. */
public final class MixinCheck implements PreLaunchEntrypoint {
	static int pass, fail;

	@Override
	public void onPreLaunch() {
		ClassLoader cl = getClass().getClassLoader();
		try {
			check(cl,"net.minecraft.client.gui.Font","coordglitch$sequence","coordglitch$string");
        } catch (Throwable t) {
			t.printStackTrace();
			fail++;
		}
		System.out.println("MIXIN CHECK: " + pass + " passed, " + fail + " failed");
		System.exit(fail > 0 ? 1 : 0);
	}

	static void check(ClassLoader cl, String name, String... handlers) throws Exception {
		Class<?> target = Class.forName(name, false, cl);
		for (String h : handlers) {
			boolean found = false;
			for (Method m : target.getDeclaredMethods()) if (m.getName().contains(h)) found = true;
			ok(h + " in " + name, found);
		}
	}

	static void ok(String what, boolean good) {
		if (good) pass++; else { fail++; System.out.println("FAIL " + what); }
	}
}
