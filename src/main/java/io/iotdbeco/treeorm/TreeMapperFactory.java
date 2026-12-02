package io.iotdbeco.treeorm;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.lang.reflect.Type;
import java.util.List;

public final class TreeMapperFactory {
    private TreeMapperFactory() {
    }

    public static <T> T create(Class<T> mapperType, TreeModel model, TreeStatementGenerator generator) {
        if (mapperType == null || !mapperType.isInterface()) {
            throw new IllegalArgumentException("Mapper type must be an interface");
        }
        Object mapper = Proxy.newProxyInstance(mapperType.getClassLoader(), new Class<?>[]{mapperType},
                new MapperInvocationHandler(model, generator));
        return mapperType.cast(mapper);
    }

    private static final class MapperInvocationHandler implements InvocationHandler {
        private final TreeModel model;
        private final TreeStatementGenerator generator;

        private MapperInvocationHandler(TreeModel model, TreeStatementGenerator generator) {
            if (model == null || generator == null) {
                throw new IllegalArgumentException("Model and statement generator are required");
            }
            this.model = model;
            this.generator = generator;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if (method.getDeclaringClass() == Object.class) {
                if ("toString".equals(method.getName())) {
                    return method.getDeclaringClass().getSimpleName() + " proxy for " + proxy.getClass().getInterfaces()[0].getName();
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                if ("equals".equals(method.getName())) {
                    return proxy == args[0];
                }
            }
            TreeSelect select = method.getAnnotation(TreeSelect.class);
            if (select == null) {
                throw new TreeException("Mapper method requires TreeSelect");
            }
            Object[] actualArgs = args == null ? new Object[0] : args;
            TreeStatement statement = generator.prepareSelect(select.value(), method.getParameters(), actualArgs);
            Type returnType = method.getGenericReturnType();
            if (returnType instanceof ParameterizedType) {
                ParameterizedType parameterizedType = (ParameterizedType) returnType;
                if (parameterizedType.getRawType() != List.class
                        || !(parameterizedType.getActualTypeArguments()[0] instanceof Class)) {
                    throw new TreeException("Mapper collection results must use List with a concrete element type");
                }
                @SuppressWarnings("unchecked")
                Class<Object> elementType = (Class<Object>) parameterizedType.getActualTypeArguments()[0];
                return model.executeQuery(elementType, statement);
            }
            if (!(returnType instanceof Class)) {
                throw new TreeException("Mapper method must return an entity or List of entities");
            }
            @SuppressWarnings("unchecked")
            Class<Object> resultType = (Class<Object>) returnType;
            return model.executeQueryOne(resultType, statement);
        }
    }
}
