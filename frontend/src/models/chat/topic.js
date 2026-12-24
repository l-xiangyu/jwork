/**
 * Topic — 话题数据模型
 * 1:1 对齐原版 models/chat/topic/index.ts
 *
 * 实现 ConversationTopic 接口，提供话题数据的创建、更新、克隆能力
 */
class Topic {
  /**
   * @param {Object} data - ConversationTopic 数据
   * @param {string} data.id - 话题ID
   * @param {string} data.name - 话题名称
   * @param {string} data.description - 话题描述
   * @param {string} data.conversation_id - 所属会话ID
   * @param {number} [data.created_at] - 创建时间戳(ms)
   * @param {number} [data.updated_at] - 更新时间戳(ms)
   */
  constructor(data) {
    /** 话题ID */
    this.id = data.id
    /** 话题名称 */
    this.name = data.name
    /** 话题描述 */
    this.description = data.description
    /** 所属会话ID */
    this.conversation_id = data.conversation_id
    /** 创建时间 */
    this.created_at = data.created_at || Date.now()
    /** 更新时间 */
    this.updated_at = data.updated_at || Date.now()
  }

  /**
   * 更新话题名称
   * @param {string} name 新名称
   */
  updateName(name) {
    this.name = name
    this.updated_at = Date.now()
  }

  /**
   * 更新话题描述
   * @param {string} description 新描述
   */
  updateDescription(description) {
    this.description = description
    this.updated_at = Date.now()
  }

  /**
   * 克隆话题
   * @returns {Topic} 新的话题实例
   */
  clone() {
    return new Topic({
      id: this.id,
      name: this.name,
      description: this.description,
      conversation_id: this.conversation_id,
      created_at: this.created_at,
      updated_at: this.updated_at,
    })
  }

  /**
   * 转换为纯对象（用于序列化到 IndexedDB）
   * @returns {Object}
   */
  toObject() {
    return {
      id: this.id,
      name: this.name,
      description: this.description,
      conversation_id: this.conversation_id,
      created_at: this.created_at,
      updated_at: this.updated_at,
    }
  }
}

export default Topic
