import chatDb from '@/database/chat'

/**
 * 对话 IndexedDB 持久化服务
 * 对应原版 services/chat/conversation/ConversationDbService.ts
 *
 * 存储对话列表、未读数、置顶/免打扰状态等
 * 删除操作使用软删除（status = Hidden），不物理删除
 */
var ConversationStatus = {
  Normal: 0,
  Hidden: 1
}

/** 安全获取对话表，返回 table 或 null */
function getConvTable() {
  try {
    var table = chatDb.getConversationTable()
    return table || null
  } catch (e) {
    return null
  }
}

class ConversationDbService {
  /**
   * 从数据库加载正常状态的会话
   */
  loadNormalConversationsFromDB(organizationCode, userId) {
    var table = getConvTable()
    if (!table) {
      throw new Error('Conversation table not found')
    }
    return table
      .where({
        user_organization_code: organizationCode,
        status: ConversationStatus.Normal
      })
      .toArray()
  }

  /**
   * 获取单个会话
   */
  getConversation(conversationId) {
    var table = getConvTable()
    if (!table) {
      return Promise.resolve(undefined)
    }
    return table
      .where({ id: conversationId })
      .first()
  }

  /**
   * 批量保存会话
   */
  addConversationsToDB(conversations) {
    var table = getConvTable()
    if (!table) return

    var data = conversations.map(function (conv) {
      return typeof conv.toObject === 'function' ? conv.toObject() : conv
    })

    return table.bulkPut(data)
      .then(function () {
        console.log('addConversationsToDB success, count:', data.length)
      })
      .catch(function (err) {
        console.error('addConversationsToDB error', err)
      })
  }

  /**
   * 批量更新会话
   */
  updateConversations(conversationList) {
    var table = getConvTable()
    if (!table) {
      console.error('Conversation table not found')
      return Promise.resolve(undefined)
    }
    return table.bulkPut(conversationList)
  }

  /**
   * 更新单个会话
   */
  updateConversation(id, data) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, data)
  }

  /**
   * 删除会话（软删除 → Hidden）
   */
  deleteConversation(id) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { status: ConversationStatus.Hidden })
      .then(function () {
        console.log('deleteConversation success', id)
      })
      .catch(function (err) {
        console.error('deleteConversation error', err)
      })
  }

  /**
   * 批量删除会话
   */
  deleteConversations(ids) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.bulkUpdate(
      ids.map(function (key) {
        return { key: key, changes: { status: ConversationStatus.Hidden } }
      })
    )
      .then(function () {
        console.log('deleteConversations success, count:', ids.length)
      })
      .catch(function (err) {
        console.error('deleteConversations error', err)
      })
  }

  /**
   * 更新当前话题 ID
   */
  updateCurrentTopicId(id, topicId) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { current_topic_id: topicId })
  }

  /**
   * 更新置顶状态
   */
  updateTopStatus(id, isTop) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { is_top: isTop })
  }

  /**
   * 更新免打扰状态
   */
  updateNotDisturbStatus(id, isNotDisturb) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { is_not_disturb: isNotDisturb })
  }

  /**
   * 更新话题默认打开状态
   */
  updateTopicDefaultOpen(id, open) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { topic_default_open: open })
  }

  /**
   * 更新会话状态
   */
  updateStatus(id, status) {
    var table = getConvTable()
    if (!table) return Promise.resolve(undefined)
    return table.update(id, { status: status })
  }

  /**
   * 更新未读数
   */
  updateUnreadDots(id, unreadDots, topicUnreadDots) {
    var table = getConvTable()
    if (!table) {
      console.error('Conversation table not found')
      return Promise.resolve(undefined)
    }
    return table.update(id, {
      unread_dots: unreadDots,
      topic_unread_dots: topicUnreadDots
    }).catch(function (err) {
      console.error('updateUnreadDots error', err)
    })
  }
}

export default new ConversationDbService()
