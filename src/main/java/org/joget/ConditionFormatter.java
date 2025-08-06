package org.joget;

import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.displaytag.util.LookupUtil;
import org.joget.apps.app.service.AppPluginUtil;
import org.joget.apps.app.service.AppUtil;
import org.joget.apps.datalist.model.DataList;
import org.joget.apps.datalist.model.DataListColumn;
import org.joget.apps.datalist.model.DataListColumnFormatDefault;
import org.joget.commons.util.LogUtil;
import org.joget.commons.util.StringUtil;
import org.joget.commons.util.TimeZoneUtil;
import org.mozilla.javascript.Scriptable;

public class ConditionFormatter extends DataListColumnFormatDefault {
    private final static String MESSAGE_PATH = "messages/ConditionFormatter";
    
    public String getName() {
        return "Condition Formatter";
    }

    public String getVersion() {
        return "5.0.0";
    }

    public String getDescription() {
        return AppPluginUtil.getMessage("org.joget.ConditionFormatter.pluginDesc", getClassName(), MESSAGE_PATH);
    }

    public String getLabel() {
        return AppPluginUtil.getMessage("org.joget.ConditionFormatter.pluginLabel", getClassName(), MESSAGE_PATH);
    }

    public String getClassName() {
        return getClass().getName();
    }

    public String getPropertyOptions() {
        return AppUtil.readPluginResource(getClass().getName(), "/properties/datalist/conditionFormatter.json", null, true, MESSAGE_PATH);
    }

    public String format(DataList dataList, DataListColumn column, Object row, Object value) {
        Object[] conditions = (Object[]) getProperty("conditions");
        if (conditions != null && conditions.length > 0) {
            for (Object o : conditions) {
                Map ruleMap = (HashMap) o;
                
                String rule = ruleMap.get("rule").toString();
                String format = ruleMap.get("format").toString();
                
                if (isMatch(rule, row)) {
                    return formatValue(format, row);
                }
            }
        }
        return (value != null)?value.toString():"";
    }
    
    protected boolean isMatch(String rule, Object row) {
        Map variables = new HashMap();
        rule = prepareExpression(rule, row, variables);
        Object result = evaluateExpression(rule, variables);
        
        if (result != null && result instanceof Boolean) {
            return (Boolean) result;
        }
        return false;
    }
    
    protected String formatValue(String format, Object row) {
        Map variables = new HashMap();
        format = prepareExpression(format, row, variables);
        Object result = evaluateExpression(format, variables);
        
        if (result != null) {
            return result.toString();
        }
        return "";
    }
    
    protected String prepareExpression(String expr, Object row, Map variables) {
        Pattern pattern = Pattern.compile("\\{([a-zA-Z0-9_]+)\\}");
        Matcher matcher = pattern.matcher(expr);
        
        while (matcher.find()) {
            String key = matcher.group(1);
            Object value = evaluate(row, key);
            if (value != null) {
                variables.put(key, value);
                expr = expr.replaceAll(StringUtil.escapeRegex("{"+key+"}"), key);
            }
        }
        
        return expr;
    }
    
    protected Object evaluate(Object row, String propertyName) {
        if (propertyName != null && !propertyName.isEmpty()) {
            try {
                Object value = LookupUtil.getBeanProperty(row, propertyName);

                //handle for lowercase propertyName
                if (value == null) {
                    value = LookupUtil.getBeanProperty(row, propertyName.toLowerCase());
                }
                if (value != null && value instanceof Date) {
                    value = TimeZoneUtil.convertToTimeZone((Date) value, null, AppUtil.getAppDateFormat());
                }
                return value;
            } catch (Exception e) {}
        }
        return null;
    }
    
    protected Object evaluateExpression(String expr, Map variables) {
        org.mozilla.javascript.Context cx = org.mozilla.javascript.Context.enter();
        Scriptable scope = cx.initStandardObjects(null);

        java.lang.Object eval;
        try {
            prepareContext(scope, variables);
            eval = cx.evaluateString(scope, expr, "", 1, null);
            return eval;
        } catch (Exception e) {
            LogUtil.error(getClassName(), e, expr);
        } finally {
            org.mozilla.javascript.Context.exit();
        }
        return null;
    }
    
    protected void prepareContext(Scriptable scope, Map variables)
            throws Exception {
        Iterator iter = variables.entrySet().iterator();
        while (iter.hasNext()) {
            Map.Entry me = (Map.Entry) iter.next();
            String key = me.getKey().toString();
            java.lang.Object value = me.getValue();
            scope.put(key, scope, value);
        }
    }
}
