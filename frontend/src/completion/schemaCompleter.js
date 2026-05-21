/**
 * 从 JSON Schema 生成自动补全提示
 */
export function createSchemaCompleter(schema) {
  if (!schema || !schema.properties) {
    return () => []
  }

  const properties = schema.properties
  const required = schema.required || []

  return (context) => {
    const word = context.matchBefore(/\w*/)
    if (!word || (word.from === word.to && !context.explicit)) {
      return null
    }

    const options = []

    for (const [name, def] of Object.entries(properties)) {
      const isRequired = required.includes(name)
      const hint = []
      if (isRequired) hint.push('必填')
      hint.push(def.type)
      if (def.description) hint.push(def.description)

      options.push({
        label: name,
        type: def.type,
        info: hint.join(' - '),
        boost: isRequired ? 1 : 0,
        apply: name + ': '
      })
    }

    return {
      from: word.from,
      options: options
    }
  }
}

/**
 * 根据字段类型生成值补全
 */
export function createValueCompleter(fieldType) {
  const valueOptions = {
    boolean: [
      { label: 'true', apply: 'true' },
      { label: 'false', apply: 'false' }
    ],
    string: [],
    integer: [],
    number: []
  }

  return (context) => {
    const word = context.matchBefore(/\w*/)
    if (!word || (word.from === word.to && !context.explicit)) {
      return null
    }

    const options = valueOptions[fieldType] || []
    if (options.length === 0) {
      return null
    }

    return {
      from: word.from,
      options: options
    }
  }
}
