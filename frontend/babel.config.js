const isTest = process.env.NODE_ENV === 'test'

module.exports = {
  presets: [
    ['@vue/app', {
      modules: isTest ? 'commonjs' : false,
      useBuiltIns: isTest ? false : 'entry',
    }]
  ]
}
