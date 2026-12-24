package io.github.aeroloc.xposed.hook

import android.content.Context
import android.os.Binder
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

object PhoneHooks {
    private const val TAG = "AeroLoc.Phone"
    private val NONE = Any()

    private data class MethodKey(
        val clazz: Class<*>,
        val name: String,
        val paramTypes: List<Class<*>>
    )

    private data class FieldKey(
        val clazz: Class<*>,
        val name: String,
    )

    private val methodCache = ConcurrentHashMap<MethodKey, Any>()
    private val fieldCache = ConcurrentHashMap<FieldKey, Any>()

    fun buildSpecs(
        classLoader: ClassLoader,
        configState: HookConfigState,
        logger: (Int, String, String) -> Unit,
    ): List<HookSpec> {
        val specs = mutableListOf<HookSpec>()
        val pimClass = runCatching {
            Class.forName("com.android.phone.PhoneInterfaceManager", false, classLoader)
        }.getOrNull()

        if (pimClass == null) {
            logger(Log.WARN, TAG, "PhoneInterfaceManager not found in com.android.phone")
            return specs
        }

        val declaredMethods = safeDeclaredMethods(pimClass)

        // getAllCellInfo：目标应用返回 emptyList() 或空 ParceledListSlice
        declaredMethods
            .filter { !Modifier.isAbstract(it.modifiers) && it.name == "getAllCellInfo" }
            .forEach { method ->
                val knownPkgIdx = method.parameterTypes.indexOfFirst { it == String::class.java }
                specs.add(HookSpec(hookIdFor(method), method, XposedInterface.Hooker { chain ->
                    val cfg = configState.snapshot
                    if (!cfg.enabled || !cfg.blockCellInfo) return@Hooker chain.proceed()

                    val callerPkg = resolveCallerPackage(chain.thisObject, chain.args, cfg, knownPkgIdx)
                    if (cfg.isTarget(callerPkg)) {
                        val retGuard = HookReturnGuards.resolveEmptyListOrSlice(method.returnType)
                        if (retGuard.handled) {
                            return@Hooker retGuard.value
                        }
                    }
                    chain.proceed()
                },),)
            }

        // getCellLocation：目标应用返回 null（仅返回值类型允许空对象时）
        declaredMethods
            .filter { !Modifier.isAbstract(it.modifiers) && it.name == "getCellLocation" }
            .forEach { method ->
                val knownPkgIdx = method.parameterTypes.indexOfFirst { it == String::class.java }
                specs.add(HookSpec(hookIdFor(method), method, XposedInterface.Hooker { chain ->
                    val cfg = configState.snapshot
                    if (!cfg.enabled || !cfg.blockCellInfo) return@Hooker chain.proceed()

                    val callerPkg = resolveCallerPackage(chain.thisObject, chain.args, cfg, knownPkgIdx)
                    if (cfg.isTarget(callerPkg) && HookReturnGuards.isNullableObjectReturnType(method.returnType)) {
                        return@Hooker null
                    }
                    chain.proceed()
                },),)
            }

        // requestCellInfoUpdate：目标应用回调 onCellInfo(emptyList)；
        // 回调失败或返回类型不支持时回退 chain.proceed()，避免调用方永久挂起。
        declaredMethods
            .filter { !Modifier.isAbstract(it.modifiers) && it.name == "requestCellInfoUpdate" }
            .forEach { method ->
                val knownPkgIdx = method.parameterTypes.indexOfFirst { it == String::class.java }
                specs.add(HookSpec(hookIdFor(method), method, XposedInterface.Hooker { chain ->
                    val cfg = configState.snapshot
                    if (!cfg.enabled || !cfg.blockCellInfo) return@Hooker chain.proceed()

                    val callerPkg = resolveCallerPackage(chain.thisObject, chain.args, cfg, knownPkgIdx)
                    if (cfg.isTarget(callerPkg)) {
                        val retGuard = HookReturnGuards.resolveSuccessSuppressValue(method.returnType)
                        if (retGuard.handled) {
                            if (invokeEmptyCellInfoCallback(chain.args)) {
                                return@Hooker retGuard.value
                            }
                            logger(
                                Log.WARN,
                                TAG,
                                "requestCellInfoUpdate: could not invoke ICellInfoCallback.onCellInfo(List) for $callerPkg; falling back to chain.proceed()",
                            )
                        }
                    }
                    chain.proceed()
                },),)
            }

        return specs
    }

    /**
     * Clears cached reflective Method/Field lookups before module retirement during hot reload.
     */
    fun shutdown() {
        methodCache.clear()
        fieldCache.clear()
    }

    internal fun hookIdFor(method: Method): String {
        val params = method.parameterTypes.joinToString(",") { it.name }
        return "aeroloc:phone:${method.declaringClass.name}#${method.name}($params)"
    }

    /**
     * Strictly matches `onCellInfo(List)` by exact parameter type [List::class.java] and returns true
     * only when the callback was found and invoked without throwing.
     */
    internal fun invokeEmptyCellInfoCallback(args: List<Any?>): Boolean {
        for (arg in args) {
            if (arg == null) continue
            val onCellInfoMethod = findMethodInHierarchy(arg.javaClass, "onCellInfo", List::class.java)
                ?: safeMethods(arg.javaClass).firstOrNull { m ->
                    m.name == "onCellInfo" &&
                        m.parameterCount == 1 &&
                        m.parameterTypes[0] == List::class.java
                }
                ?: continue

            val invoked = runCatching {
                onCellInfoMethod.invoke(arg, Collections.emptyList<Any>())
                true
            }.getOrDefault(false)

            if (invoked) return true
        }
        return false
    }

    /**
     * Strict caller package resolution (CallerIdentity & Calling UID authoritative):
     * 1. Check `CallerIdentity` argument (`getPackageName()`).
     * 2. Resolve via `Binder.getCallingUid()` + `mApp.packageManager.getPackagesForUid(uid)`.
     *    If an explicit String argument exists in `uidPackages`, return that exact verified package.
     *    Otherwise fall back to `uidPackages`.
     * 3. Only if UID < 10000 or `uidPackages` is unavailable, inspect ONLY [knownPkgArgIndex]
     *    (never scanning arbitrary String arguments such as `callingFeatureId` / `attributionTag`).
     */
    private fun resolveCallerPackage(
        thisObject: Any?,
        args: List<Any?>,
        cfg: HookConfigSnapshot,
        knownPkgArgIndex: Int = -1,
    ): String? {
        // 优先取 CallerIdentity 参数
        for (arg in args) {
            if (arg != null && arg.javaClass.name.endsWith("CallerIdentity")) {
                val pkg = runCatching {
                    findMethodInHierarchy(arg.javaClass, "getPackageName")?.invoke(arg) as? String
                }.getOrNull()
                if (!pkg.isNullOrEmpty()) return pkg
            }
        }

        // 其次按 Binder 调用 UID 反查包名
        val uid = Binder.getCallingUid()
        if (uid >= 10000 && thisObject != null) {
            val uidPackages = runCatching {
                val field = findFieldInHierarchy(thisObject.javaClass, "mApp") ?: return@runCatching null
                val ctx = field.get(thisObject) as? Context ?: return@runCatching null
                ctx.packageManager?.getPackagesForUid(uid)
            }.getOrNull()

            if (!uidPackages.isNullOrEmpty()) {
                for (arg in args) {
                    if (arg is String && arg in uidPackages) {
                        return arg
                    }
                }
                return uidPackages.firstOrNull { cfg.isTarget(it) } ?: uidPackages.firstOrNull()
            }
        }

        // UID < 10000 或反查失败时：仅信已知参数位置上的 callingPackage
        if (knownPkgArgIndex in args.indices) {
            val candidate = args[knownPkgArgIndex] as? String
            if (!candidate.isNullOrEmpty()) return candidate
        }
        return null
    }

    private fun findMethodInHierarchy(
        clazz: Class<*>,
        name: String,
        vararg paramTypes: Class<*>
    ): Method? {
        val key = MethodKey(clazz, name, paramTypes.toList())
        methodCache[key]?.let { cached ->
            return if (cached === NONE) null else cached as Method
        }

        var found: Method? = null
        var cur: Class<*>? = clazz
        while (cur != null && cur != Any::class.java && found == null) {
            safeDeclaredMethods(cur).firstOrNull { m ->
                m.name == name && m.parameterTypes.contentEquals(paramTypes)
            }?.let {
                it.isAccessible = true
                found = it
            }
            cur = cur.superclass
        }

        methodCache[key] = found ?: NONE
        return found
    }

    private fun safeDeclaredMethods(clazz: Class<*>): List<Method> {
        return runCatching { clazz.declaredMethods.asList() }.getOrDefault(emptyList())
    }

    private fun safeMethods(clazz: Class<*>): List<Method> {
        return runCatching { clazz.methods.asList() }.getOrDefault(emptyList())
    }

    private fun findFieldInHierarchy(clazz: Class<*>, name: String): Field? {
        val key = FieldKey(clazz, name)
        fieldCache[key]?.let { cached ->
            return if (cached === NONE) null else cached as Field
        }

        var found: Field? = null
        var cur: Class<*>? = clazz
        while (cur != null && cur != Any::class.java && found == null) {
            runCatching {
                val f = cur.getDeclaredField(name)
                f.isAccessible = true
                found = f
            }.let { }
            cur = cur.superclass
        }

        fieldCache[key] = found ?: NONE
        return found
    }
}
