package com.anxin.agent.llm;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按模型名解析 LlmProvider；支持 {@link Config#MODEL_REGISTRY} 动态覆盖。
 */
@Component
public class LlmFactory {

    private final ObjectMapper objectMapper;
    private final Map<String, LlmProvider> providersByName = new ConcurrentHashMap<>();
    private final Map<String, String> modelToProvider = new ConcurrentHashMap<>();

    /**
     * 注册内置 Provider 并加载环境变量中的模型映射。
     *
     * @param objectMapper JSON 序列化器
     */
    public LlmFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        LlmProvider openai = new OpenAiCompatibleProvider(objectMapper);
        LlmProvider anthropic = new AnthropicProvider(objectMapper);
        LlmProvider mock = new MockLlmProvider();
        providersByName.put(openai.getProviderName(), openai);
        providersByName.put(anthropic.getProviderName(), anthropic);
        providersByName.put(mock.getProviderName(), mock);
        applyRegistryEnv();
    }

    /**
     * 解析模型对应 Provider；未知模型默认走 OpenAI 兼容。
     *
     * @param model 模型名，空则使用 Config.LLM_MODEL
     * @return 可用的 LlmProvider 实例
     */
    public LlmProvider resolve(String model) {
        String key = model == null || model.isBlank() ? Config.LLM_MODEL : model.trim();
        String providerName = modelToProvider.getOrDefault(key.toLowerCase(Locale.ROOT),
                modelToProvider.getOrDefault(key, "openai-compatible"));
        // 环境注册表可能用原始大小写
        if (!providersByName.containsKey(providerName)) {
            providerName = modelToProvider.getOrDefault(key.toLowerCase(Locale.ROOT), "openai-compatible");
        }
        LlmProvider provider = providersByName.get(providerName);
        if (provider == null) {
            provider = providersByName.get("openai-compatible");
        }
        return provider;
    }

    /**
     * 解析调用凭证：优先按提供商环境变量，否则回退主配置。
     *
     * @param model 模型名
     * @return apiKey 与 baseUrl
     */
    public ProviderCredentials credentialsFor(String model) {
        LlmProvider provider = resolve(model);
        String name = provider.getProviderName();
        if ("anthropic".equals(name)) {
            return new ProviderCredentials(Config.ANTHROPIC_API_KEY, Config.ANTHROPIC_BASE_URL);
        }
        if ("openai-compatible".equals(name)) {
            // 主模型走 LLM_*；其它兼容也可被 env 覆盖
            if (model != null && model.toLowerCase(Locale.ROOT).contains("deepseek")) {
                return new ProviderCredentials(Config.DEEPSEEK_API_KEY, Config.DEEPSEEK_BASE_URL);
            }
            if (model != null && model.toLowerCase(Locale.ROOT).startsWith("gpt")) {
                return new ProviderCredentials(Config.OPENAI_API_KEY, Config.OPENAI_BASE_URL);
            }
            return new ProviderCredentials(Config.LLM_API_KEY, Config.LLM_BASE_URL);
        }
        if ("mock".equals(name)) {
            return new ProviderCredentials("mock", "mock://local");
        }
        return new ProviderCredentials(Config.LLM_API_KEY, Config.LLM_BASE_URL);
    }

    /**
     * 解析 {@link Config#MODEL_REGISTRY} 环境变量，覆盖内置模型→Provider 映射。
     */
    private void applyRegistryEnv() {
        String registry = Config.MODEL_REGISTRY;
        if (registry == null || registry.isBlank()) {
            return;
        }
        // 格式：model=provider,model2=provider2
        for (String pair : registry.split(",")) {
            String item = pair.trim();
            if (item.isEmpty()) {
                continue;
            }
            int eq = item.indexOf('=');
            if (eq <= 0 || eq >= item.length() - 1) {
                LogUtils.warn("[LlmFactory] 忽略非法 MODEL_REGISTRY 项: {}", item);
                continue;
            }
            String model = item.substring(0, eq).trim();
            String provider = item.substring(eq + 1).trim();
            if (!providersByName.containsKey(provider)) {
                LogUtils.warn("[LlmFactory] 未知 provider={}，跳过 model={}", provider, model);
                continue;
            }
            modelToProvider.put(model, provider);
            modelToProvider.put(model.toLowerCase(Locale.ROOT), provider);
        }
    }

	/**
	 * LLM 调用凭证（apiKey + baseUrl）。
	 *
	 * @param apiKey  API 密钥
	 * @param baseUrl 服务根地址
	 */
	public record ProviderCredentials(String apiKey, String baseUrl) {
		public ProviderCredentials(String apiKey, String baseUrl) {
			this.apiKey = apiKey != null ? apiKey : "";
			this.baseUrl = baseUrl != null ? baseUrl : "";
		}
	}

    /**
     * 注册或替换 Provider 实现（供测试注入 Mock）。
     *
     * @param provider 提供商实例
     */
    public void registerProvider(LlmProvider provider) {
        if (provider != null) {
            providersByName.put(provider.getProviderName(), provider);
        }
    }

    /**
     * 绑定模型名到 Provider（供测试或运行时覆盖）。
     *
     * @param model        模型名
     * @param providerName Provider 标识
     */
    public void bindModel(String model, String providerName) {
        if (model != null && providerName != null) {
            modelToProvider.put(model, providerName);
            modelToProvider.put(model.toLowerCase(Locale.ROOT), providerName);
        }
    }

    /**
     * 返回当前模型→Provider 映射快照（调试用）。
     *
     * @return 不可变副本
     */
    public Map<String, String> snapshotModelMap() {
        return new HashMap<>(modelToProvider);
    }
}
